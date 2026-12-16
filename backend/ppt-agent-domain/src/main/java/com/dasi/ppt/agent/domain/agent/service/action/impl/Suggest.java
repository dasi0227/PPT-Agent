package com.dasi.ppt.agent.domain.agent.service.action.impl;

import com.dasi.ppt.agent.domain.agent.repository.IAgentRepository;
import com.dasi.ppt.agent.domain.agent.service.action.Action;
import com.dasi.ppt.agent.domain.agent.service.action.ActionExecutor.ActionContext;
import com.dasi.ppt.agent.domain.agent.service.action.entity.ActionRecord;
import com.dasi.ppt.agent.domain.agent.service.prompt.impl.SuggestPrompt;
import com.dasi.ppt.agent.domain.shared.gateway.ILlmGateway;
import com.dasi.ppt.agent.domain.shared.service.DeckService;
import com.dasi.ppt.agent.domain.shared.service.ThreadService;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.RequiredArgsConstructor;
import lombok.experimental.SuperBuilder;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

import java.util.HashSet;
import java.util.List;

import static com.dasi.ppt.agent.domain.shared.exception.BusinessException.invalid;

@Component("suggest")
@RequiredArgsConstructor
public class Suggest implements Action<Suggest.Request, Suggest.Response> {

    private final DeckService deckService;
    private final SuggestPrompt suggestPrompt;
    private final ILlmGateway llmGateway;
    private final ObjectMapper objectMapper;
    private final ThreadService threadService;
    private final IAgentRepository agentRepository;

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
        private List<String> requests;
    }

    @Getter
    @SuperBuilder
    @AllArgsConstructor
    @NoArgsConstructor
    public static class Output extends ActionOutput {
        private List<String> requests;
    }

    @Override
    public Response execute(Request request) {
        // 1. 结合当前文稿、受理时的计划和会话历史生成建议
        ActionContext actionContext = request.getActionContext();
        SuggestPrompt.Input suggestInput = SuggestPrompt.Input.builder()
                .deck(deckService.readDeck(actionContext.getActionRecord().getProjectId()))
                .plan(actionContext.getPlan())
                .history(actionContext.getHistory())
                .build();
        ILlmGateway.LlmRequest llmRequest = ILlmGateway.LlmRequest.builder()
                .messages(suggestPrompt.assemble(suggestInput))
                .toolDefinitions(List.of())
                .modelConfigs(actionContext.getModelConfigs())
                .build();
        AssistantMessage assistantMessage = llmGateway.call(llmRequest).getAssistantMessage();
        Output output = ActionOutput.readOutput(objectMapper, assistantMessage, request.getOutputSchema(), Output.class);

        // 2. 按推荐顺序保留零至三条互不重复的建议
        List<String> requests = output.getRequests().stream().map(String::strip).toList();
        if (requests.size() > 3 || new HashSet<>(requests).size() != requests.size()) {
            throw invalid("建议最多三条，且不能重复。");
        }
        return Response.builder().requests(requests).build();
    }

    @Override
    public boolean tryApply(ActionContext actionContext, Response response) {
        // 1. 仅接受最新用户指令对应的最后一次建议
        threadService.checkCancelled();
        ActionRecord actionRecord = actionContext.getActionRecord();
        return agentRepository.isLatestSuggestion(actionRecord.getSessionId(), actionRecord.getId(), actionContext.getLastInstructionId());
    }
}
