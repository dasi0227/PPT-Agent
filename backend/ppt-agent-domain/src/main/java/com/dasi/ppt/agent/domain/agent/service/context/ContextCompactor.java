package com.dasi.ppt.agent.domain.agent.service.context;

import com.dasi.ppt.agent.domain.shared.gateway.ILlmGateway;
import com.dasi.ppt.agent.domain.agent.repository.IAgentRepository;
import com.dasi.ppt.agent.domain.agent.service.prompt.impl.CompactPrompt;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class ContextCompactor {

    private final CompactPrompt compactPrompt;
    private final ILlmGateway llmGateway;
    private final IAgentRepository agentRepository;
}
