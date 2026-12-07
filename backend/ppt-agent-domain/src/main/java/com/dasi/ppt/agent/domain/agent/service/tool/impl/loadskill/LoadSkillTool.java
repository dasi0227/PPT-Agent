package com.dasi.ppt.agent.domain.agent.service.tool.impl.loadskill;

import com.dasi.ppt.agent.domain.agent.service.tool.enumeration.ToolStatus;
import com.dasi.ppt.agent.domain.agent.service.tool.Tool;
import com.dasi.ppt.agent.domain.asset.model.entity.Asset;
import com.dasi.ppt.agent.domain.asset.model.enumeration.AssetType;
import com.dasi.ppt.agent.domain.asset.service.AssetService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component("load_skill")
@RequiredArgsConstructor
public class LoadSkillTool implements Tool<LoadSkillRequest> {

    private final AssetService assetService;

    @Override
    public LoadSkillResponse execute(LoadSkillRequest loadSkillRequest) {
        String skillId = loadSkillRequest.getSkillId();
        Asset asset = loadSkillRequest.getToolContext().getRunState().getActiveSkills()
                .computeIfAbsent(skillId, assetId -> assetService.getEnabledAsset(assetId, AssetType.SKILL));
        return LoadSkillResponse.builder()
                .toolStatus(ToolStatus.COMPLETED)
                .asset(asset)
                .build();
    }
}
