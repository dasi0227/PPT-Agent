package com.dasi.ppt.agent.domain.agent.service.input;

import com.dasi.ppt.agent.domain.agent.repository.IAgentRepository;
import com.dasi.ppt.agent.domain.agent.service.hook.HookDispatcher;
import com.dasi.ppt.agent.domain.agent.service.input.entity.UserInstruction;
import com.dasi.ppt.agent.domain.agent.service.interaction.InteractionExecutor;
import com.dasi.ppt.agent.domain.agent.service.run.entity.RunInfo;
import com.dasi.ppt.agent.domain.agent.service.run.entity.RunState;
import com.dasi.ppt.agent.domain.shared.entity.SessionMessage;
import com.dasi.ppt.agent.domain.shared.event.EventPublisher;
import com.dasi.ppt.agent.domain.shared.service.DeckService;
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

    /** 追加用户指令。 */
    public void append(RunInfo runInfo, String messageId, UserInstruction userInstruction) {
        throw new UnsupportedOperationException();
    }

    /** 提取并处理下一条用户指令。 */
    public SessionMessage extract(RunState runState) {
        throw new UnsupportedOperationException();
    }
}
