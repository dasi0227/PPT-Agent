package com.dasi.ppt.agent.interfaces.controller.session.vo;

import com.dasi.ppt.agent.domain.agent.model.enumeration.PlanStepStatus;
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
public class SessionStateVo {
    private String revision;
    private PlanVo plan;
    private ContextWindowVo contextWindow;
    private String activeRunId;
    @JsonProperty("active_command_ids")
    private List<String> activeActionIds;
    private List<String> suggestions;

    @Builder
    @Getter
    @AllArgsConstructor
    @NoArgsConstructor
    public static class PlanVo {
        private String runId;
        private List<PlanStepVo> steps;
    }

    @Builder
    @Getter
    @AllArgsConstructor
    @NoArgsConstructor
    public static class PlanStepVo {
        private String title;
        private PlanStepStatus planStepStatus;
    }

    @Builder
    @Getter
    @AllArgsConstructor
    @NoArgsConstructor
    public static class ContextWindowVo {
        private long current;
        private long total;
        private long thresholdMin;
        private long thresholdMax;
        private ContextDetailsVo details;
    }

    @Builder
    @Getter
    @AllArgsConstructor
    @NoArgsConstructor
    public static class ContextDetailsVo {
        private List<TokenBreakdownItemVo> systemPrompt;
        private List<TokenBreakdownItemVo> runtime;
        private List<TokenBreakdownItemVo> chatHistory;
        private List<TokenBreakdownItemVo> readFile;
        private List<TokenBreakdownItemVo> other;
    }

    @Builder
    @Getter
    @AllArgsConstructor
    @NoArgsConstructor
    public static class TokenBreakdownItemVo {
        private String name;
        private long tokens;
    }
}
