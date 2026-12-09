package com.dasi.ppt.agent.domain.agent.service.tool.impl;

import com.dasi.ppt.agent.domain.agent.model.entity.Run;
import com.dasi.ppt.agent.domain.agent.service.interaction.InteractionExecutor;
import com.dasi.ppt.agent.domain.agent.service.interaction.enumeration.InteractionDecision;
import com.dasi.ppt.agent.domain.agent.service.interaction.impl.EditInteraction;
import com.dasi.ppt.agent.domain.agent.service.run.RunState;
import com.dasi.ppt.agent.domain.agent.service.run.enumeration.RunStatus;
import com.dasi.ppt.agent.domain.agent.service.tool.Tool;
import com.dasi.ppt.agent.domain.agent.service.tool.enumeration.ToolError;
import com.dasi.ppt.agent.domain.agent.service.tool.enumeration.ToolStatus;
import com.dasi.ppt.agent.domain.project.model.entity.Constraint;
import com.dasi.ppt.agent.domain.project.model.enumeration.FileType;
import com.dasi.ppt.agent.domain.project.service.DeckService;
import com.dasi.ppt.agent.domain.shared.exception.BusinessException;
import com.dasi.ppt.agent.domain.shared.exception.ErrorCode;
import com.dasi.ppt.agent.domain.shared.gateway.IFileGateway;
import com.dasi.ppt.agent.domain.shared.service.PathService;
import com.dasi.ppt.agent.domain.shared.service.SchemaService;
import com.dasi.ppt.agent.domain.shared.util.HashUtil;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.RequiredArgsConstructor;
import lombok.experimental.SuperBuilder;
import org.springframework.stereotype.Component;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;

import java.nio.file.Path;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.CancellationException;

@Component("edit_constraint")
@RequiredArgsConstructor
public class EditConstraint implements Tool<EditConstraint.Request> {

    private final IFileGateway fileGateway;
    private final PathService pathService;
    private final SchemaService schemaService;
    private final DeckService deckService;
    private final InteractionExecutor interactionExecutor;
    private final ObjectMapper objectMapper;

    @Getter
    @SuperBuilder
    @NoArgsConstructor
    public static class Request extends Tool.ToolRequest {
        private String type;
        private List<String> prohibitions;
        private List<String> requirements;
    }

    @Getter
    @SuperBuilder
    @NoArgsConstructor
    public static class Response extends Tool.ToolResponse {
        private Constraint content;
    }

    @Override
    public Response execute(Request request) {
        // 1. 解析路径并读取当前文件
        String toolCallId = request.getToolContext().getToolCall().id();
        String projectId = request.getToolContext().getProjectId();
        RunState runState = request.getToolContext().getRunState();
        Run run = runState.getRun();
        Path filePath = pathService.constraint(projectId);
        String fileName = filePath.getFileName().toString();
        byte[] currentBytes = fileGateway.readFile(filePath);
        String currentHash = HashUtil.contentHash(currentBytes);

        // 2. 校验已有文件的已读基准
        if (currentBytes != null) {
            String baselineHash = runState.getReadBaselines().get(fileName);
            if (baselineHash == null) {
                return Response.builder()
                        .toolStatus(ToolStatus.FAILED)
                        .toolError(ToolError.TOOL_EXECUTE_FAIL)
                        .reason("修改已有全局约束前尚未读取当前文件内容：" + fileName)
                        .correction("请先调用 read_deck 读取 constraint 获取当前内容，再调用 edit_constraint 修改。")
                        .build();
            }
            if (!baselineHash.equals(currentHash)) {
                return Response.builder()
                        .toolStatus(ToolStatus.FAILED)
                        .toolError(ToolError.TOOL_EXECUTE_FAIL)
                        .reason("全局约束自上次读取后已发生变化：" + fileName)
                        .correction("请先调用 read_deck 重新读取最新 constraint 后，再调用 edit_constraint 提交修改。")
                        .build();
            }
        }

        // 3. 解码旧值并按目标类别合并生成候选定稿
        Constraint current = schemaService.decode(FileType.CONSTRAINT, currentBytes, Constraint.class);
        Constraint base = current != null ? current : Constraint.empty();
        Constraint.Rules textualRules = base.getTextual();
        Constraint.Rules visualRules = base.getVisual();
        if ("textual".equals(request.getType())) {
            textualRules = Constraint.Rules.builder()
                    .requirements(Objects.requireNonNullElse(request.getRequirements(), textualRules.getRequirements()))
                    .prohibitions(Objects.requireNonNullElse(request.getProhibitions(), textualRules.getProhibitions()))
                    .build();
        } else if ("visual".equals(request.getType())) {
            visualRules = Constraint.Rules.builder()
                    .requirements(Objects.requireNonNullElse(request.getRequirements(), visualRules.getRequirements()))
                    .prohibitions(Objects.requireNonNullElse(request.getProhibitions(), visualRules.getProhibitions()))
                    .build();
        }
        Constraint proposal = Constraint.builder()
                .textual(textualRules)
                .visual(visualRules)
                .build();

        // 4. 预校验候选文档结构
        try {
            schemaService.validate(FileType.CONSTRAINT, objectMapper.writeValueAsBytes(proposal));
        } catch (BusinessException ex) {
            return Response.builder()
                    .toolStatus(ToolStatus.FAILED)
                    .toolError(ToolError.TOOL_ARGUMENT_INVALID)
                    .reason(ex.getMessage())
                    .correction("请检查 constraint 列表条数与单条长度要求后重试。")
                    .build();
        }

        // 5. 按设置发起资料审批，并合并用户在审批中的修订
        Constraint constraint = proposal;
        String feedback = null;
        InteractionDecision interactionDecision = null;
        if (runState.getRunConfig().isRequireEditApproval()) {
            // 5.1 构造审批表单并阻塞等待用户答复
            EditInteraction.Form form = EditInteraction.Form.builder()
                    .resource(FileType.CONSTRAINT)
                    .base(current == null ? null : objectMapper.valueToTree(current))
                    .proposal(objectMapper.valueToTree(proposal))
                    .build();
            EditInteraction editInteraction = EditInteraction.builder().form(form).build();
            EditInteraction.Answer answer = interactionExecutor.await(run, toolCallId, editInteraction);
            interactionDecision = answer.getInteractionDecision();
            feedback = answer.getFeedback();

            // 5.2 用户拒绝时直接返回受阻结果，不写磁盘
            if (interactionDecision == InteractionDecision.REFUSE) {
                return Response.builder()
                        .toolStatus(ToolStatus.BLOCKED)
                        .interactionDecision(InteractionDecision.REFUSE)
                        .reason("用户拒绝了全局约束修改。")
                        .feedback(feedback)
                        .build();
            }

            // 5.3 用户批准且提交修订稿时，解析并覆盖为最终定稿
            if (answer.getDraft() != null) {
                try {
                    constraint = objectMapper.treeToValue(answer.getDraft(), Constraint.class);
                } catch (JacksonException ex) {
                    return Response.builder()
                            .toolStatus(ToolStatus.FAILED)
                            .toolError(ToolError.TOOL_ARGUMENT_INVALID)
                            .reason("审批修订稿格式无效：" + ex.getMessage())
                            .correction("请让用户重新核对 constraint 字段格式后提交。")
                            .build();
                }
            }
        }

        // 6. 写入前复核取消状态
        if (run.getRunStatus() == RunStatus.CANCELLING || run.getRunStatus() == RunStatus.CANCELLED) {
            throw new CancellationException();
        }

        // 7. 由 DeckService 在项目写锁内复核基准与提交
        String contentHash;
        try {
            contentHash = deckService.saveConstraint(projectId, currentHash, constraint, run.getId());
        } catch (BusinessException ex) {
            if (ex.getErrorCode() == ErrorCode.CONTENT_CONFLICT) {
                return Response.builder()
                        .toolStatus(ToolStatus.FAILED)
                        .toolError(ToolError.TOOL_EXECUTE_FAIL)
                        .reason(ex.getMessage())
                        .correction("文件在提交前已被其他操作修改，请先调用 read_deck 重新读取最新 constraint 后重试。")
                        .build();
            }
            if (ex.getErrorCode() == ErrorCode.INVALID_ARGUMENT) {
                return Response.builder()
                        .toolStatus(ToolStatus.FAILED)
                        .toolError(ToolError.TOOL_ARGUMENT_INVALID)
                        .reason(ex.getMessage())
                        .correction("请根据校验错误修正 constraint 字段后重试。")
                        .build();
            }
            throw ex;
        }

        // 8. 更新已读基准并返回完整定稿
        runState.getReadBaselines().put(fileName, contentHash);
        return Response.builder()
                .toolStatus(ToolStatus.COMPLETED)
                .interactionDecision(interactionDecision)
                .feedback(feedback)
                .content(constraint)
                .build();
    }
}
