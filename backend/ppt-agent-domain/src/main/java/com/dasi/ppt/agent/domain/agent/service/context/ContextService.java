package com.dasi.ppt.agent.domain.agent.service.context;

import com.dasi.ppt.agent.domain.agent.repository.IAgentRepository;
import com.dasi.ppt.agent.domain.agent.service.prompt.impl.GossipPrompt;
import com.dasi.ppt.agent.domain.agent.service.prompt.impl.ModePrompt;
import com.dasi.ppt.agent.domain.asset.service.AssetService;
import com.dasi.ppt.agent.domain.shared.gateway.IFileGateway;
import com.dasi.ppt.agent.domain.shared.service.DeckService;
import com.dasi.ppt.agent.domain.shared.service.PathService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class ContextService {

    private final IAgentRepository agentRepository;
    private final IFileGateway fileGateway;
    private final PathService pathService;
    private final DeckService deckService;
    private final AssetService assetService;
    private final ModePrompt modePrompt;
    private final GossipPrompt gossipPrompt;
}
