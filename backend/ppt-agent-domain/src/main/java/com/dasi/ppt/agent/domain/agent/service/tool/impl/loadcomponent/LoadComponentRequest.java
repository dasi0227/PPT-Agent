package com.dasi.ppt.agent.domain.agent.service.tool.impl.loadcomponent;

import com.dasi.ppt.agent.domain.agent.service.tool.Tool;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

@Getter
@SuperBuilder
@NoArgsConstructor(access = AccessLevel.PRIVATE)
public class LoadComponentRequest extends Tool.ToolRequest {

    @JsonProperty("component_id")
    private String componentId;
}
