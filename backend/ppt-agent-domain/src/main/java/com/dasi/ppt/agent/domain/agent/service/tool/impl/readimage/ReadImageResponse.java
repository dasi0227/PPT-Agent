package com.dasi.ppt.agent.domain.agent.service.tool.impl.readimage;

import com.dasi.ppt.agent.domain.agent.service.tool.Tool;
import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Builder;
import lombok.Getter;
import lombok.experimental.SuperBuilder;

@Getter
@SuperBuilder
public class ReadImageResponse extends Tool.ToolResponse {

    @JsonIgnore
    private final byte[] image;

    @JsonProperty("image")
    private final Reference reference;

    @Builder
    public record Reference(String source, String id, @JsonProperty("slide_id") String slideId) {}
}
