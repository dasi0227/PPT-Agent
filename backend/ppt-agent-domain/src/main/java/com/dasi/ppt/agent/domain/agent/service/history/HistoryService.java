package com.dasi.ppt.agent.domain.agent.service.history;

import com.dasi.ppt.agent.domain.agent.repository.IAgentRepository;
import com.dasi.ppt.agent.domain.agent.service.interaction.InteractionCoordinator;
import com.dasi.ppt.agent.domain.setting.service.SettingService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class HistoryService {

    private final IAgentRepository agentRepository;
    private final SettingService settingService;
    private final InteractionCoordinator interactionCoordinator;
}
