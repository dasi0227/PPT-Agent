package com.dasi.ppt.agent.domain.shared.entity;

import lombok.Builder;
import lombok.Getter;

import java.util.List;

@Getter
@Builder
public class Deck {
    private Document<Meta> meta;
    private Document<Constraint> constraint;
    private Document<Outline> outline;
    private List<Slide> slides;

    @Getter
    @Builder
    public static class Slide {
        private String slideId;
        private Document<Spec> spec;
        private Document<String> html;
    }
}
