package com.dasi.ppt.agent.domain.agent.service.tool.impl.readimage;

import com.dasi.ppt.agent.domain.agent.service.tool.Tool;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

@Getter
@SuperBuilder
@NoArgsConstructor(access = AccessLevel.PRIVATE)
public class ReadImageRequest extends Tool.ToolRequest {

    @JsonProperty("attachment_id")
    private String attachmentId;
    @JsonProperty("slide_id")
    private String slideId;
}
