package com.dasi.ppt.agent.domain.agent.service.input.entity;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.util.List;

@Builder
@Getter
@AllArgsConstructor
@NoArgsConstructor
public class DomSelection {
    private Rect rect;
    private List<Target> targets;

    @Builder
    @Getter
    @AllArgsConstructor
    @NoArgsConstructor
    public static class Rect {
        private double x;
        private double y;
        private double width;
        private double height;
    }

    @Builder
    @Getter
    @AllArgsConstructor
    @NoArgsConstructor
    public static class Target {
        private String targetId;
        private String tag;
        private Fingerprint fingerprint;
        private Rect rect;
    }

    @Builder
    @Getter
    @AllArgsConstructor
    @NoArgsConstructor
    public static class Fingerprint {
        private String tag;
        private int siblingIndex;
        private String stableId;
        private List<String> classes;
        private List<Ancestor> ancestors;
    }

    @Builder
    @Getter
    @AllArgsConstructor
    @NoArgsConstructor
    public static class Ancestor {
        private String tag;
        private String stableId;
        private String classSummary;
        private int siblingIndex;
    }
}
