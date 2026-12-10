package com.dasi.ppt.agent.domain.agent.model.entity;

import com.dasi.ppt.agent.domain.agent.service.action.enumeration.ActionType;
import com.dasi.ppt.agent.domain.setting.model.entity.ModelConfigSettings;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.util.Map;

@Builder
@Getter
@NoArgsConstructor
@AllArgsConstructor
public class RunConfig {
    private ModelConfigSettings main;
    private ModelConfigSettings mainFallback;
    private ModelConfigSettings sideDefault;
    private ModelConfigSettings sideFallback;
    private Map<ActionType, ModelConfigSettings> actionRoutes;
    private boolean requireEditApproval;
    private boolean requireRiskApproval;
    private boolean autoRenameEnabled;
    private boolean autoSuggestEnabled;
}
