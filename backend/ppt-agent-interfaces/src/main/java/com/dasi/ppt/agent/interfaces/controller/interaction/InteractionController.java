package com.dasi.ppt.agent.interfaces.controller.interaction;

import com.dasi.ppt.agent.domain.agent.service.interaction.Interaction;
import com.dasi.ppt.agent.domain.agent.service.interaction.InteractionCoordinator;
import com.dasi.ppt.agent.interfaces.controller.interaction.dto.AnswerInteractionDto;
import com.dasi.ppt.agent.interfaces.controller.interaction.vo.InteractionFormVo;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
public class InteractionController {

    private final InteractionCoordinator interactionCoordinator;

    @GetMapping("/runs/{runId}/interactions/{toolCallId}")
    public InteractionFormVo getInteraction(@PathVariable String runId, @PathVariable String toolCallId) {
        Interaction<?, ?> interaction = interactionCoordinator.getPendingInteraction(runId, toolCallId);
        return InteractionFormVo.builder()
                .interactionType(interaction.getInteractionType())
                .form(interaction.getForm())
                .build();
    }

    @PostMapping("/interactions/answer")
    public void answer(@Valid @RequestBody AnswerInteractionDto request) {
        interactionCoordinator.answer(request.getRunId(), request.getToolCallId(), request.getInteractionType(), request.getAnswer());
    }
}
