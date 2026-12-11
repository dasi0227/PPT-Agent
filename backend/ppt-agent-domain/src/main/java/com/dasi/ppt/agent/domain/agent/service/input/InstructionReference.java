package com.dasi.ppt.agent.domain.agent.service.input;

import com.dasi.ppt.agent.domain.agent.model.enumeration.InstructionReferenceType;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Builder
@Getter
@AllArgsConstructor
@NoArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class InstructionReference {
    @JsonProperty("type")
    private InstructionReferenceType referenceType;
    private String assetId;
    private String slideId;
    private String attachmentId;
    private String originalName;
    private String selectionId;
    private Integer markerNo;
    private String html;
    private String htmlHash;
    private String comment;
    private DomSelection region;
}
