package com.dasi.ppt.agent.domain.agent.model.entity;

import com.dasi.ppt.agent.domain.agent.model.enumeration.PlanStepStatus;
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
        private PlanStepStatus planStepStatus;
    }
}
