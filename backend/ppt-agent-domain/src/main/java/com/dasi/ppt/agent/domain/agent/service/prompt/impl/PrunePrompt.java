package com.dasi.ppt.agent.domain.agent.service.prompt.impl;

import com.dasi.ppt.agent.domain.shared.entity.SessionMessage;
import com.dasi.ppt.agent.domain.agent.service.prompt.PromptAssembler;
import com.dasi.ppt.agent.domain.shared.gateway.IJevGateway.JevRequest;
import com.dasi.ppt.agent.domain.shared.service.ImageService;
import io.github.premocloud.typesafe.Choice;
import io.github.premocloud.typesafe.TypeSafeQuestion;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

import java.util.List;
import java.util.Map;

@Component
public class PrunePrompt extends PromptAssembler<PrunePrompt.Input, JevRequest> {

    private final String JEV_PRUNE = load("jev/prune.md");
    private final Map<String, String> OPTIONS = Map.of(
            "needed", "Required to complete the task",
            "possible", "May be required, or the evidence is insufficient to rule it out",
            "not_needed", "Unnecessary throughout the entire task");

    private final Map<String, TypeSafeQuestion> questions = Map.of(
            "meta", Choice.of("Will the task require edit_meta to change presentation basics?", OPTIONS),
            "constraint", Choice.of("Will the task require edit_constraint to change deck-wide text or visual rules?", OPTIONS),
            "outline", Choice.of("Will the task require edit_outline to change the deck structure, titles or page order?", OPTIONS));

    public PrunePrompt(ObjectMapper objectMapper, ImageService imageService) {
        super(objectMapper, imageService);
    }

    @Builder
    @Getter
    @AllArgsConstructor
    @NoArgsConstructor
    public static class Input {
        private List<SessionMessage> history;       // 对话历史
        private String userInstruction;             // 用户指令
    }

    @Override
    public JevRequest assemble(Input input) {
        String text = String.join("\n\n",
                JEV_PRUNE,
                wrap("conversation_history", formatDialogue(input.getHistory())),
                wrap("current_user_input", input.getUserInstruction()));
        return JevRequest.builder()
                .text(text)
                .questions(questions)
                .build();
    }
}
