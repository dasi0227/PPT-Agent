package com.dasi.ppt.agent.domain.agent.service.action.impl;

import com.dasi.ppt.agent.domain.agent.service.action.Action;
import com.dasi.ppt.agent.domain.agent.service.prompt.impl.PolishPromptAssembler;
import com.dasi.ppt.agent.domain.gateway.ILlmGateway;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.RequiredArgsConstructor;
import lombok.experimental.SuperBuilder;
import org.springframework.stereotype.Component;

@Component("polish")
@RequiredArgsConstructor
public class PolishAction implements Action<PolishAction.Request> {

    private final PolishPromptAssembler polishPromptAssembler;
    private final ILlmGateway llmGateway;

    @Getter
    @SuperBuilder
    @AllArgsConstructor
    @NoArgsConstructor
    public static class Request extends ActionRequest {
        private String text;
        private String baseActionId;
        private String feedback;
    }

    @Getter
    @SuperBuilder
    @AllArgsConstructor
    @NoArgsConstructor
    public static class Response extends ActionResponse {
        private String title;
        private String content;
        private boolean changed;
    }

    @Override
    public Response execute(Request request) {
        throw new UnsupportedOperationException();
    }
}
