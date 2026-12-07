package com.dasi.ppt.agent.domain.agent.service.tool.impl.readresource;

import com.dasi.ppt.agent.domain.agent.service.tool.Tool;
import com.dasi.ppt.agent.domain.project.model.enumeration.DeckFileType;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

@Getter
@SuperBuilder
@NoArgsConstructor(access = AccessLevel.PRIVATE)
public class ReadResourceRequest extends Tool.ToolRequest {

    @JsonProperty("type")
    private DeckFileType deckFileType;
    @JsonProperty("slide_id")
    private String slideId;
}
