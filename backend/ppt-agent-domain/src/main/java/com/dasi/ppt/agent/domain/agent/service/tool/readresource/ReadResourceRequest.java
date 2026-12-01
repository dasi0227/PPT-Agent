package com.dasi.ppt.agent.domain.agent.service.tool.readresource;

import com.dasi.ppt.agent.domain.agent.service.tool.ToolRequest;
import com.dasi.ppt.agent.domain.project.model.enumeration.DeckFileType;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Getter;
import lombok.experimental.SuperBuilder;

@Getter
@SuperBuilder
public class ReadResourceRequest extends ToolRequest {

    @JsonProperty("type")
    private final DeckFileType deckFileType;
    private final String slideId;
}
