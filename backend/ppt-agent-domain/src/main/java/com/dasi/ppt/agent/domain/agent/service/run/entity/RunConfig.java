package com.dasi.ppt.agent.domain.agent.service.run.entity;

import com.dasi.ppt.agent.domain.agent.service.action.enumeration.ActionType;
import com.dasi.ppt.agent.domain.setting.model.entity.ModelConfigSettings;
import lombok.*;

import java.util.Map;

@Builder
@Data
@NoArgsConstructor
@AllArgsConstructor
public class RunConfig {
    private ModelConfigSettings selectedModel;
    private ModelConfigSettings mainFallback;
    private ModelConfigSettings sideDefault;
    private ModelConfigSettings sideFallback;
    private Map<ActionType, ModelConfigSettings> actionRoutes;
    private boolean requireEditApproval;
    private boolean requireRiskApproval;
    private boolean autoRenameEnabled;
    private boolean autoSuggestEnabled;
}
