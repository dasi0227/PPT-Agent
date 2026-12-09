package com.dasi.ppt.agent.domain.project.model.entity;

import com.dasi.ppt.agent.domain.project.model.enumeration.SlideElementType;
import com.dasi.ppt.agent.domain.project.model.enumeration.SlidePurpose;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.util.List;

@Builder
@Getter
@AllArgsConstructor
@NoArgsConstructor
public class Spec {
    private SlidePurpose purpose;
    private String core;
    private String layout;
    private List<Element> elements;

    @Builder
    @Getter
    @AllArgsConstructor
    @NoArgsConstructor
    public static class Element {
        @JsonProperty("type")
        private SlideElementType slideElementType;
        private String intent;
    }
}
