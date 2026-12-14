package com.dasi.ppt.agent.interfaces.controller.project.vo;

import com.dasi.ppt.agent.domain.shared.entity.Constraint;
import com.dasi.ppt.agent.domain.shared.entity.Deck;
import com.dasi.ppt.agent.domain.shared.entity.Meta;
import com.dasi.ppt.agent.domain.shared.entity.Outline;
import com.dasi.ppt.agent.domain.shared.entity.Spec;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.util.LinkedHashMap;
import java.util.Map;

@Builder
@Getter
@AllArgsConstructor
@NoArgsConstructor
public class DeckInfoVo {
    private Meta meta;
    private Constraint constraint;
    private Outline outline;
    private Map<String, SlideContentVo> slides;
    private DeckHashesVo hashes;

    public static DeckInfoVo toVo(Deck deck) {
        Map<String, SlideContentVo> slides = new LinkedHashMap<>();
        Map<String, SlideHashesVo> hashes = new LinkedHashMap<>();
        deck.getSlides().forEach(slide -> {
            String slideId = slide.getSlideId();
            slides.put(slideId, SlideContentVo.builder()
                    .spec(slide.getSpec().getContent())
                    .html(slide.getHtml().getContent())
                    .build());
            hashes.put(slideId, SlideHashesVo.builder()
                    .spec(slide.getSpec().getHash())
                    .html(slide.getHtml().getHash())
                    .build());
        });
        return DeckInfoVo.builder()
                .meta(deck.getMeta().getContent())
                .constraint(deck.getConstraint().getContent())
                .outline(deck.getOutline().getContent())
                .slides(slides)
                .hashes(DeckHashesVo.builder()
                        .meta(deck.getMeta().getHash())
                        .constraint(deck.getConstraint().getHash())
                        .outline(deck.getOutline().getHash())
                        .slides(hashes)
                        .build())
                .build();
    }

    @Builder
    @Getter
    @AllArgsConstructor
    @NoArgsConstructor
    public static class SlideContentVo {
        private Spec spec;
        private String html;
    }

    @Builder
    @Getter
    @AllArgsConstructor
    @NoArgsConstructor
    public static class DeckHashesVo {
        private String meta;
        private String constraint;
        private String outline;
        private Map<String, SlideHashesVo> slides;
    }

    @Builder
    @Getter
    @AllArgsConstructor
    @NoArgsConstructor
    public static class SlideHashesVo {
        private String spec;
        private String html;
    }
}
