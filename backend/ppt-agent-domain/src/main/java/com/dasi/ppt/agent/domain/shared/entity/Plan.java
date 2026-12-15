package com.dasi.ppt.agent.domain.shared.entity;

import com.dasi.ppt.agent.domain.shared.enumeration.StepStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.util.List;

@Builder
@Getter
@AllArgsConstructor
@NoArgsConstructor
public class Plan {
    private List<PlanStep> steps;

    @Builder
    @Getter
    @AllArgsConstructor
    @NoArgsConstructor
    public static class PlanStep {
        private String title;
        private StepStatus stepStatus;
    }
}
