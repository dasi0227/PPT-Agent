package com.dasi.ppt.agent.interfaces.controller.setting.vo;

import com.dasi.ppt.agent.domain.setting.model.entity.BehaviorSettings;
import lombok.Builder;
import lombok.Getter;

@Builder
@Getter
public class BehaviorSettingsVo {
    private boolean autoRenameEnabled;
    private boolean autoSuggestEnabled;
    private boolean showToolFailures;
    private boolean requireResourceApproval;
    private boolean requireHighRiskApproval;

    public static BehaviorSettingsVo toVo(BehaviorSettings behaviorSettings) {
        return BehaviorSettingsVo.builder()
                .autoRenameEnabled(behaviorSettings.getAutoRenameEnabled())
                .autoSuggestEnabled(behaviorSettings.getAutoSuggestEnabled())
                .showToolFailures(behaviorSettings.getShowToolFailures())
                .requireResourceApproval(behaviorSettings.getRequireResourceApproval())
                .requireHighRiskApproval(behaviorSettings.getRequireHighRiskApproval())
                .build();
    }
}
