package com.dasi.ppt.agent.domain.agent.service.input;

import com.dasi.ppt.agent.domain.agent.repository.IAgentRepository;
import com.dasi.ppt.agent.domain.agent.service.hook.HookDispatcher;
import com.dasi.ppt.agent.domain.agent.service.interaction.InteractionExecutor;
import com.dasi.ppt.agent.domain.shared.service.DeckService;
import com.dasi.ppt.agent.domain.shared.event.EventPublisher;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class InputService {

    private final IAgentRepository agentRepository;
    private final DeckService deckService;
    private final InteractionExecutor interactionExecutor;
    private final HookDispatcher hookDispatcher;
    private final EventPublisher eventPublisher;
}
