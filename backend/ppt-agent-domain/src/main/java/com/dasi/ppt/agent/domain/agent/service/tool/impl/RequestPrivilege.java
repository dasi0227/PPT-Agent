package com.dasi.ppt.agent.domain.agent.service.tool.impl;

import com.dasi.ppt.agent.domain.agent.model.entity.Run;
import com.dasi.ppt.agent.domain.agent.model.entity.RunScope;
import com.dasi.ppt.agent.domain.agent.repository.IAgentRepository;
import com.dasi.ppt.agent.domain.agent.service.interaction.InteractionExecutor;
import com.dasi.ppt.agent.domain.agent.service.interaction.enumeration.InteractionDecision;
import com.dasi.ppt.agent.domain.agent.service.interaction.impl.ScopeInteraction;
import com.dasi.ppt.agent.domain.agent.service.run.RunState;
import com.dasi.ppt.agent.domain.agent.service.run.enumeration.RunStatus;
import com.dasi.ppt.agent.domain.agent.service.tool.Tool;
import com.dasi.ppt.agent.domain.agent.service.tool.enumeration.ToolError;
import com.dasi.ppt.agent.domain.agent.service.tool.enumeration.ToolStatus;
import com.dasi.ppt.agent.domain.project.model.entity.Outline;
import com.dasi.ppt.agent.domain.project.model.enumeration.FileType;
import com.dasi.ppt.agent.domain.shared.gateway.IFileGateway;
import com.dasi.ppt.agent.domain.shared.service.PathService;
import com.dasi.ppt.agent.domain.shared.service.SchemaService;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.RequiredArgsConstructor;
import lombok.experimental.SuperBuilder;
import org.springframework.stereotype.Component;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CancellationException;

@Component("request_privilege")
@RequiredArgsConstructor
public class RequestPrivilege implements Tool<RequestPrivilege.Request> {

    private final IFileGateway fileGateway;
    private final PathService pathService;
    private final SchemaService schemaService;
    private final InteractionExecutor interactionExecutor;
    private final IAgentRepository agentRepository;

    @Getter
    @SuperBuilder
    @NoArgsConstructor
    public static class Request extends Tool.ToolRequest {
        private String reason;
        private List<String> slideIds;
    }

    @Getter
    @SuperBuilder
    @NoArgsConstructor
    public static class Response extends Tool.ToolResponse {
        private RunScope runScope;
    }

    @Override
    public Response execute(Request request) {
        // 1. 解析上下文，校验申请理由并对目标页面去重
        String toolCallId = request.getToolContext().getToolCall().id();
        String projectId = request.getToolContext().getProjectId();
        RunState runState = request.getToolContext().getRunState();
        Run run = runState.getRun();
        List<String> slideIds = List.copyOf(new LinkedHashSet<>(request.getSlideIds()));
        String reason = request.getReason().trim();
        if (reason.isEmpty()) {
            return Response.builder()
                    .toolStatus(ToolStatus.FAILED)
                    .toolError(ToolError.TOOL_ARGUMENT_INVALID)
                    .reason("申请权限理由不能为空。")
                    .correction("请说明需要扩展页面权限的具体原因后重试。")
                    .build();
        }

        // 2. 校验申请的目标页面均存在于当前大纲中
        byte[] outlineBytes = fileGateway.readFile(pathService.outline(projectId));
        Outline currentOutline = schemaService.decode(FileType.OUTLINE, outlineBytes, Outline.class);
        Set<String> outlineSlideIds = currentOutline == null ? Set.of() : currentOutline.slideIds();
        List<String> missingSlideIds = slideIds.stream()
                .filter(slideId -> !outlineSlideIds.contains(slideId))
                .toList();
        if (!missingSlideIds.isEmpty()) {
            return Response.builder()
                    .toolStatus(ToolStatus.FAILED)
                    .toolError(ToolError.NOT_FOUND)
                    .reason("申请授权的幻灯片不在当前大纲中：" + String.join("、", missingSlideIds))
                    .correction("请核对当前 outline 中的 slide_id，或先调用 edit_outline 创建页面后再申请权限。")
                    .build();
        }

        // 3. 计算当前授权与提议范围
        List<String> current = List.copyOf(run.getRunScope().getSlideIds());
        Set<String> merged = new LinkedHashSet<>(current);
        boolean changed = merged.addAll(slideIds);
        List<String> proposal = List.copyOf(merged);

        // 4. 构造范围审批表单并阻塞等待用户答复
        ScopeInteraction.Form form = ScopeInteraction.Form.builder()
                .reason(reason)
                .current(current)
                .proposal(proposal)
                .build();
        ScopeInteraction scopeInteraction = ScopeInteraction.builder().form(form).build();
        ScopeInteraction.Answer answer = interactionExecutor.await(run, toolCallId, scopeInteraction);
        InteractionDecision interactionDecision = answer.getInteractionDecision();
        String feedback = answer.getFeedback();

        // 5. 用户拒绝时保持原授权不变并返回受阻结果
        if (interactionDecision == InteractionDecision.REFUSE) {
            return Response.builder()
                    .toolStatus(ToolStatus.BLOCKED)
                    .interactionDecision(InteractionDecision.REFUSE)
                    .reason("用户拒绝了扩大页面授权范围的申请。")
                    .feedback(feedback)
                    .runScope(run.getRunScope())
                    .build();
        }

        // 6. 在 RunState 锁内复核取消状态，落库并更新内存中的授权范围
        RunScope appliedRunScope = RunScope.builder().slideIds(proposal).build();
        synchronized (runState) {
            if (run.getRunStatus() == RunStatus.CANCELLING || run.getRunStatus() == RunStatus.CANCELLED) {
                throw new CancellationException();
            }
            if (changed) {
                agentRepository.updateRunScope(run.getId(), appliedRunScope);
                run.setRunScope(appliedRunScope);
            }
        }

        // 7. 返回审批结果与最终生效范围
        return Response.builder()
                .toolStatus(ToolStatus.COMPLETED)
                .interactionDecision(interactionDecision)
                .feedback(feedback)
                .runScope(appliedRunScope)
                .build();
    }
}
