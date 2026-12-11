package com.dasi.ppt.agent.interfaces.controller.setting.vo;

import com.dasi.ppt.agent.domain.setting.model.entity.BehaviorSettings;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Builder
@Getter
@AllArgsConstructor
@NoArgsConstructor
public class BehaviorSettingsVo {
    private boolean enableAutoRename;
    private boolean enableAutoSuggest;
    private boolean showToolFailures;
    private boolean requireResourceApproval;
    private boolean requireHighRiskApproval;

    public static BehaviorSettingsVo toVo(BehaviorSettings behaviorSettings) {
        return BehaviorSettingsVo.builder()
                .enableAutoRename(behaviorSettings.getEnableAutoRename())
                .enableAutoSuggest(behaviorSettings.getEnableAutoSuggest())
                .showToolFailures(behaviorSettings.getShowToolFailures())
                .requireResourceApproval(behaviorSettings.getRequireResourceApproval())
                .requireHighRiskApproval(behaviorSettings.getRequireHighRiskApproval())
                .build();
    }
}
