package com.dasi.ppt.agent.domain.agent.service.tool.impl;

import com.dasi.ppt.agent.domain.agent.service.tool.Tool;
import com.dasi.ppt.agent.domain.agent.service.tool.enumeration.ToolStatus;
import com.dasi.ppt.agent.domain.asset.model.entity.Asset;
import com.dasi.ppt.agent.domain.asset.model.enumeration.AssetType;
import com.dasi.ppt.agent.domain.asset.service.AssetService;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.RequiredArgsConstructor;
import lombok.experimental.SuperBuilder;
import org.springframework.stereotype.Component;

@Component("load_component")
@RequiredArgsConstructor
public class LoadComponentTool implements Tool<LoadComponentTool.Request> {

    private final AssetService assetService;

    @Override
    public Response execute(Request request) {
        String componentId = request.getComponentId();
        Asset asset = request.getToolContext().getRunState().getActiveComponents()
                .computeIfAbsent(componentId, assetId -> assetService.getEnabledAsset(assetId, AssetType.COMPONENT));
        return Response.builder()
                .toolStatus(ToolStatus.COMPLETED)
                .asset(asset)
                .build();
    }

    @Getter
    @SuperBuilder
    @NoArgsConstructor(access = AccessLevel.PRIVATE)
    public static class Request extends Tool.ToolRequest {

        @JsonProperty("component_id")
        private String componentId;
    }

    @SuperBuilder
    public static class Response extends LoadAssetResponse {
    }
}
