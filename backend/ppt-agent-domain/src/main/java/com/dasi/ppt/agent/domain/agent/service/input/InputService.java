package com.dasi.ppt.agent.domain.agent.service.input;

import com.dasi.ppt.agent.domain.agent.repository.IAgentRepository;
import com.dasi.ppt.agent.domain.agent.service.hook.HookDispatcher;
import com.dasi.ppt.agent.domain.agent.service.interaction.InteractionCoordinator;
import com.dasi.ppt.agent.domain.project.service.DeckService;
import com.dasi.ppt.agent.domain.shared.sse.EventPublisher;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class InputService {

    private final IAgentRepository agentRepository;
    private final DeckService deckService;
    private final InteractionCoordinator interactionCoordinator;
    private final HookDispatcher hookDispatcher;
    private final EventPublisher eventPublisher;
}
