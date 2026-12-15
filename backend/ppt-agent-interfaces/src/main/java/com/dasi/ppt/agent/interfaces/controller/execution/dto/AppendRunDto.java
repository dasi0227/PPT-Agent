package com.dasi.ppt.agent.interfaces.controller.execution.dto;

import com.dasi.ppt.agent.domain.agent.service.input.entity.InputReference;
import com.dasi.ppt.agent.domain.agent.service.run.entity.RunScope;
import com.dasi.ppt.agent.domain.agent.service.run.enumeration.RunMode;
import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.PositiveOrZero;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.List;

@Getter
@Setter
@NoArgsConstructor(onConstructor_ = @JsonCreator)
public class AppendRunDto {

    private String sessionId;
    private String runId;
    private String messageId;
    private String text;
    @JsonProperty("mode")
    private RunMode runMode;
    private String model;
    @JsonProperty("scope")
    private RunScope runScope;
    private List<InputReference> references;
    @PositiveOrZero
    private Integer branchRevision;
}
