package com.dasi.ppt.agent.domain.agent.service.tool.impl.loadcomponent;

import com.dasi.ppt.agent.domain.agent.service.tool.enumeration.ToolStatus;
import com.dasi.ppt.agent.domain.agent.service.tool.Tool;
import com.dasi.ppt.agent.domain.asset.model.entity.Asset;
import com.dasi.ppt.agent.domain.asset.model.enumeration.AssetType;
import com.dasi.ppt.agent.domain.asset.service.AssetService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component("load_component")
@RequiredArgsConstructor
public class LoadComponentTool implements Tool<LoadComponentRequest> {

    private final AssetService assetService;

    @Override
    public LoadComponentResponse execute(LoadComponentRequest loadComponentRequest) {
        String componentId = loadComponentRequest.getComponentId();
        Asset asset = loadComponentRequest.getToolContext().getRunState().getActiveComponents()
                .computeIfAbsent(componentId, assetId -> assetService.getEnabledAsset(assetId, AssetType.COMPONENT));
        return LoadComponentResponse.builder()
                .toolStatus(ToolStatus.COMPLETED)
                .asset(asset)
                .build();
    }
}
