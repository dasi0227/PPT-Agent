package com.dasi.ppt.agent.domain.agent.service.tool.impl;

import com.dasi.ppt.agent.domain.agent.service.tool.Tool;
import com.dasi.ppt.agent.domain.asset.model.entity.Asset;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;
import org.springframework.stereotype.Component;

@Component("load_component")
public class LoadComponentTool implements Tool<LoadComponentTool.Request> {

    @Override
    public Response execute(Request request) {
        throw new UnsupportedOperationException();
    }

    @Getter
    @SuperBuilder
    @NoArgsConstructor
    public static class Request extends Tool.ToolRequest {

        private String componentId;
    }

    @Getter
    @SuperBuilder
    public static class Response extends Tool.ToolResponse {

        private final Asset asset;
    }
}
