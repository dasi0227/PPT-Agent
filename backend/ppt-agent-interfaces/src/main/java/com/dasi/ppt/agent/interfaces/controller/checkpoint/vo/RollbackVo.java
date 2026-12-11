package com.dasi.ppt.agent.interfaces.controller.checkpoint.vo;

import com.dasi.ppt.agent.domain.agent.service.input.InstructionReference;
import com.dasi.ppt.agent.domain.agent.service.run.entity.RunScope;
import com.dasi.ppt.agent.domain.agent.service.run.enumeration.RunMode;
import com.fasterxml.jackson.annotation.JsonInclude;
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
public class RollbackVo {
    private String revision;
    private RollbackInputVo input;

    @Builder
    @Getter
    @AllArgsConstructor
    @NoArgsConstructor
    public static class RollbackInputVo {
        private String text;
        private List<InstructionReference> references;
        @JsonProperty("mode")
        private RunMode runMode;
        private String model;
        @JsonInclude(JsonInclude.Include.NON_NULL)
        @JsonProperty("scope")
        private RunScope initialScope;
    }
}
