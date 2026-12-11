package com.dasi.ppt.agent.domain.agent.service.context;

import com.dasi.ppt.agent.domain.agent.repository.IAgentRepository;
import com.dasi.ppt.agent.domain.agent.service.prompt.impl.GossipPromptAssembler;
import com.dasi.ppt.agent.domain.agent.service.prompt.impl.ModePromptAssembler;
import com.dasi.ppt.agent.domain.asset.service.AssetService;
import com.dasi.ppt.agent.domain.project.service.DeckService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class ContextService {

    private final IAgentRepository agentRepository;
    private final DeckService deckService;
    private final AssetService assetService;
    private final ModePromptAssembler modePromptAssembler;
    private final GossipPromptAssembler gossipPromptAssembler;
}
