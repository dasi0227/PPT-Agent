package com.dasi.ppt.agent.domain.agent.service.action.impl;

import com.dasi.ppt.agent.domain.agent.repository.IAgentRepository;
import com.dasi.ppt.agent.domain.agent.service.action.Action;
import com.dasi.ppt.agent.domain.agent.service.action.ActionExecutor.ActionContext;
import com.dasi.ppt.agent.domain.agent.service.action.entity.ActionRecord;
import com.dasi.ppt.agent.domain.agent.service.prompt.impl.RenamePrompt;
import com.dasi.ppt.agent.domain.shared.enumeration.ProjectChangeArea;
import com.dasi.ppt.agent.domain.shared.event.EventPublisher;
import com.dasi.ppt.agent.domain.shared.event.impl.ProjectChanged;
import com.dasi.ppt.agent.domain.shared.gateway.ILlmGateway;
import com.dasi.ppt.agent.domain.shared.service.ThreadService;
import com.fasterxml.jackson.annotation.JsonIgnore;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.RequiredArgsConstructor;
import lombok.experimental.SuperBuilder;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import tools.jackson.databind.ObjectMapper;

import java.util.List;

import static com.dasi.ppt.agent.domain.shared.exception.BusinessException.invalid;

@Component("rename")
@RequiredArgsConstructor
public class Rename implements Action<Rename.Request, Rename.Response> {

    private final RenamePrompt renamePrompt;
    private final ILlmGateway llmGateway;
    private final ObjectMapper objectMapper;
    private final ThreadService threadService;
    private final IAgentRepository agentRepository;
    private final EventPublisher eventPublisher;

    @Getter
    @SuperBuilder
    @NoArgsConstructor
    public static class Request extends ActionRequest {
    }

    @Getter
    @SuperBuilder
    @AllArgsConstructor
    @NoArgsConstructor
    public static class Response extends ActionResponse {
        private String title;

        @JsonIgnore
        private boolean keep;
    }

    @Getter
    @SuperBuilder
    @AllArgsConstructor
    @NoArgsConstructor
    public static class Output extends ActionOutput {
        private String decision;
        private String title;
    }

    @Override
    public Response execute(Request request) {
        // 1. 根据受理时的标题和会话历史生成命名决策
        ActionContext actionContext = request.getActionContext();
        RenamePrompt.Input renameInput = RenamePrompt.Input.builder()
                .currentTitle(actionContext.getOriginalTitle())
                .history(actionContext.getHistory())
                .build();
        ILlmGateway.LlmRequest llmRequest = ILlmGateway.LlmRequest.builder()
                .messages(renamePrompt.assemble(renameInput))
                .toolDefinitions(List.of())
                .modelConfigs(actionContext.getModelConfigs())
                .build();
        AssistantMessage assistantMessage = llmGateway.call(llmRequest).getAssistantMessage();
        Output output = ActionOutput.readOutput(objectMapper, assistantMessage, request.getOutputSchema(), Output.class);

        // 2. 保留原标题时模型须返回 null，改名时须提供新标题
        boolean keep = "keep".equals(output.getDecision());
        if (keep != (output.getTitle() == null)) {
            throw invalid("keep 时标题必须为 null，rename 时必须提供新标题。");
        }
        return Response.builder()
                .title(keep ? actionContext.getOriginalTitle() : output.getTitle().strip())
                .keep(keep)
                .build();
    }

    @Override
    public boolean tryApply(ActionContext actionContext, Response response) {
        // 1. 复核受理时的标题，避免覆盖后续改名
        threadService.checkCancelled();
        ActionRecord actionRecord = actionContext.getActionRecord();
        String sessionId = actionRecord.getSessionId();
        if (!actionContext.getOriginalTitle().equals(agentRepository.findSessionTitle(sessionId))) {
            return false;
        }

        // 2. 按改名决策写入标题，事务提交后刷新项目会话列表
        if (!response.isKeep()) {
            agentRepository.updateSessionTitle(sessionId, response.getTitle());
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    eventPublisher.publishProject(actionRecord.getProjectId(), ProjectChanged.event(List.of(ProjectChangeArea.SESSIONS)));
                }
            });
        }
        return true;
    }
}
