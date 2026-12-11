package com.dasi.ppt.agent.interfaces.controller.setting.dto;

import com.dasi.ppt.agent.domain.setting.model.entity.BehaviorSettings;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class SaveBehaviorSettingsDto {
    private Boolean enableAutoRename;
    private Boolean enableAutoSuggest;
    private Boolean showToolFailures;
    private Boolean requireResourceApproval;
    private Boolean requireHighRiskApproval;

    public BehaviorSettings toEntity() {
        return BehaviorSettings.builder()
                .enableAutoRename(enableAutoRename)
                .enableAutoSuggest(enableAutoSuggest)
                .showToolFailures(showToolFailures)
                .requireResourceApproval(requireResourceApproval)
                .requireHighRiskApproval(requireHighRiskApproval)
                .build();
    }
}
