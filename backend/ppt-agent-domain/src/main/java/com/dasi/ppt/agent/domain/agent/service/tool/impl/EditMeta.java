package com.dasi.ppt.agent.domain.agent.service.tool.impl;

import com.dasi.ppt.agent.domain.agent.service.change.ChangeService;
import com.dasi.ppt.agent.domain.agent.service.interaction.InteractionExecutor;
import com.dasi.ppt.agent.domain.agent.service.interaction.enumeration.InteractionDecision;
import com.dasi.ppt.agent.domain.agent.service.interaction.impl.EditInteraction;
import com.dasi.ppt.agent.domain.agent.service.run.entity.RunInfo;
import com.dasi.ppt.agent.domain.agent.service.run.entity.RunState;
import com.dasi.ppt.agent.domain.agent.service.tool.Tool;
import com.dasi.ppt.agent.domain.agent.service.tool.enumeration.ToolError;
import com.dasi.ppt.agent.domain.agent.service.tool.enumeration.ToolStatus;
import com.dasi.ppt.agent.domain.agent.service.change.entity.Change;
import com.dasi.ppt.agent.domain.project.service.ProjectService;
import com.dasi.ppt.agent.domain.shared.entity.Document;
import com.dasi.ppt.agent.domain.shared.entity.Meta;
import com.dasi.ppt.agent.domain.shared.enumeration.BaselineState;
import com.dasi.ppt.agent.domain.shared.enumeration.ErrorCode;
import com.dasi.ppt.agent.domain.shared.enumeration.FileType;
import com.dasi.ppt.agent.domain.shared.exception.BusinessException;
import com.dasi.ppt.agent.domain.shared.service.DeckService;
import com.dasi.ppt.agent.domain.shared.service.PathService;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.RequiredArgsConstructor;
import lombok.experimental.SuperBuilder;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.exc.MismatchedInputException;

import java.util.Objects;

@Component("edit_meta")
@RequiredArgsConstructor
public class EditMeta implements Tool<EditMeta.Request> {

    private final ProjectService projectService;
    private final DeckService deckService;
    private final ChangeService changeService;
    private final InteractionExecutor interactionExecutor;
    private final ObjectMapper objectMapper;

    @Getter
    @SuperBuilder
    @AllArgsConstructor
    @NoArgsConstructor
    public static class Request extends Tool.ToolRequest {
        private String title;
        private String audience;
        private String goal;
        private String language;
        private String count;
    }

    @Getter
    @SuperBuilder
    @AllArgsConstructor
    @NoArgsConstructor
    public static class Response extends Tool.ToolResponse {
        private Meta content;
        private Change change;
    }

    @Override
    public Response execute(Request request) {
        // 1. 解析路径并读取当前文件
        String toolCallId = request.getToolContext().getToolCall().id();
        String projectId = request.getToolContext().getProjectId();
        RunState runState = request.getToolContext().getRunState();
        RunInfo runInfo = runState.getRunInfo();
        String fileName = PathService.documentName(FileType.META);
        Document<Meta> before = deckService.readMeta(projectId);
        String currentHash = before.getHash();

        // 2. 校验已有文件的已读基准
        BaselineState baselineState = BaselineState.resolve(currentHash, runState.getReadBaselines().get(fileName));
        if (baselineState == BaselineState.UNTRACKED) {
            return Response.builder()
                    .toolStatus(ToolStatus.FAILED)
                    .toolError(ToolError.TOOL_EXECUTE_FAIL)
                    .reason("修改已有基本信息前尚未读取当前文件内容：" + fileName)
                    .correction("请先调用 read_deck 读取 meta 获取当前内容，再调用 edit_meta 修改。")
                    .build();
        }
        if (baselineState == BaselineState.STALE) {
            return Response.builder()
                    .toolStatus(ToolStatus.FAILED)
                    .toolError(ToolError.TOOL_EXECUTE_FAIL)
                    .reason("基本信息自上次读取后已发生变化：" + fileName)
                    .correction("请先调用 read_deck 重新读取最新 meta 后，再调用 edit_meta 提交修改。")
                    .build();
        }

        // 3. 按字段合并生成候选定稿
        Meta current = before.getValue();
        Meta base = current != null ? current : Meta.empty();
        Meta proposal = Meta.builder()
                .title(Objects.requireNonNullElse(request.getTitle(), base.getTitle()))
                .language(Objects.requireNonNullElse(request.getLanguage(), base.getLanguage()))
                .count(Objects.requireNonNullElse(request.getCount(), base.getCount()))
                .audience(Objects.requireNonNullElse(request.getAudience(), base.getAudience()))
                .goal(Objects.requireNonNullElse(request.getGoal(), base.getGoal()))
                .build();

        // 4. 仅在需要审批时预校验候选内容并等待用户答复
        Meta meta = proposal;
        Response.ResponseBuilder<?, ?> responseBuilder = Response.builder();
        if (runState.getRunConfig().isRequireEditApproval()) {
            // 4.1 校验审批提案
            try {
                deckService.validateMeta(proposal);
            } catch (BusinessException ex) {
                if (ex.getErrorCode() != ErrorCode.INVALID_ARGUMENT) {
                    throw ex;
                }
                return responseBuilder
                        .toolStatus(ToolStatus.FAILED)
                        .toolError(ToolError.TOOL_ARGUMENT_INVALID)
                        .reason(ex.getMessage())
                        .correction("请检查 meta 字段长度与格式要求后重试。")
                        .build();
            }

            // 4.2 构造审批表单并阻塞等待用户答复
            EditInteraction.Form form = EditInteraction.Form.builder()
                    .resource(FileType.META)
                    .base(current == null ? null : objectMapper.valueToTree(current))
                    .proposal(objectMapper.valueToTree(proposal))
                    .build();
            EditInteraction editInteraction = EditInteraction.builder().form(form).build();
            EditInteraction.Answer answer = interactionExecutor.await(runState, toolCallId, editInteraction);
            responseBuilder.interactionDecision(answer.getInteractionDecision()).feedback(answer.getFeedback());

            // 4.3 用户拒绝时直接返回受阻结果，不写磁盘
            if (answer.getInteractionDecision() == InteractionDecision.REFUSE) {
                return responseBuilder
                        .toolStatus(ToolStatus.BLOCKED)
                        .reason("用户拒绝了基本信息修改。")
                        .build();
            }

            // 4.4 用户批准且提交修订稿时，解析并覆盖为最终定稿
            if (answer.getDraft() != null) {
                try {
                    meta = objectMapper.treeToValue(answer.getDraft(), Meta.class);
                } catch (MismatchedInputException ex) {
                    return responseBuilder
                            .toolStatus(ToolStatus.FAILED)
                            .toolError(ToolError.TOOL_ARGUMENT_INVALID)
                            .reason("审批修订稿格式无效：" + ex.getMessage())
                            .correction("请让用户重新核对 meta 字段格式后提交。")
                            .build();
                }
            }
        }

        // 5. 在项目锁内复核基准、校验定稿并提交
        Document<Meta> after;
        try {
            after = projectService.saveMeta(projectId, currentHash, meta, runInfo.getId());
        } catch (BusinessException ex) {
            if (ex.getErrorCode() == ErrorCode.CONTENT_CONFLICT) {
                return responseBuilder
                        .toolStatus(ToolStatus.FAILED)
                        .toolError(ToolError.TOOL_EXECUTE_FAIL)
                        .reason(ex.getMessage())
                        .correction("文件在提交前已被其他操作修改，请先调用 read_deck 重新读取最新 meta 后重试。")
                        .build();
            }
            if (ex.getErrorCode() == ErrorCode.INVALID_ARGUMENT) {
                return responseBuilder
                        .toolStatus(ToolStatus.FAILED)
                        .toolError(ToolError.TOOL_ARGUMENT_INVALID)
                        .reason(ex.getMessage())
                        .correction("请根据校验错误修正 meta 字段后重试。")
                        .build();
            }
            throw ex;
        }

        // 6. 记录本次编辑和净变更并返回完整定稿
        Change change = changeService.recordChange(runState, FileType.META, null, before, after);
        return responseBuilder
                .toolStatus(ToolStatus.COMPLETED)
                .change(change)
                .content(after.getValue())
                .build();
    }
}
