package com.dasi.ppt.agent.domain.agent.service.action.impl;

import com.dasi.ppt.agent.domain.agent.service.action.Action;
import com.dasi.ppt.agent.domain.agent.service.prompt.impl.CommitPromptAssembler;
import com.dasi.ppt.agent.domain.gateway.IGitGateway;
import com.dasi.ppt.agent.domain.gateway.ILlmGateway;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.RequiredArgsConstructor;
import lombok.experimental.SuperBuilder;
import org.springframework.stereotype.Component;

import java.util.List;

@Component("commit")
@RequiredArgsConstructor
public class CommitAction implements Action<CommitAction.Request> {

    private final CommitPromptAssembler commitPromptAssembler;
    private final ILlmGateway llmGateway;
    private final IGitGateway gitGateway;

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
        private boolean empty;
        private String title;
        private List<String> items;
        private String hash;
        private String branch;
        private Integer filesChanged;
        private Integer insertions;
        private Integer deletions;
        private Long committedAt;
    }

    @Override
    public Response execute(Request request) {
        throw new UnsupportedOperationException();
    }
}
