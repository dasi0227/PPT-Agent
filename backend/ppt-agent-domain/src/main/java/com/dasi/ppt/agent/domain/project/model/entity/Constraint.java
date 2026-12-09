package com.dasi.ppt.agent.domain.project.model.entity;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.util.List;

@Builder
@Getter
@AllArgsConstructor
@NoArgsConstructor
public class Constraint {
    private Rules textual;
    private Rules visual;

    @Builder
    @Getter
    @AllArgsConstructor
    @NoArgsConstructor
    public static class Rules {
        private List<String> requirements;
        private List<String> prohibitions;
    }

    public static Constraint empty() {
        return Constraint.builder()
                .textual(Rules.builder().requirements(List.of()).prohibitions(List.of()).build())
                .visual(Rules.builder().requirements(List.of()).prohibitions(List.of()).build())
                .build();
    }
}
