package com.dasi.ppt.agent.domain.agent.service.tool.impl;

import com.dasi.ppt.agent.domain.agent.service.tool.Tool;
import com.dasi.ppt.agent.domain.asset.model.entity.Asset;
import com.dasi.ppt.agent.domain.asset.service.AssetService;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.RequiredArgsConstructor;
import lombok.experimental.SuperBuilder;
import org.springframework.stereotype.Component;

@Component("load_skill")
@RequiredArgsConstructor
public class LoadSkill implements Tool<LoadSkill.Request> {

    private final AssetService assetService;

    @Override
    public Response execute(Request request) {
        throw new UnsupportedOperationException();
    }

    @Getter
    @SuperBuilder
    @NoArgsConstructor
    public static class Request extends Tool.ToolRequest {
        private String skillId;
    }

    @Getter
    @SuperBuilder
    public static class Response extends Tool.ToolResponse {
        private final Asset asset;
    }
}
