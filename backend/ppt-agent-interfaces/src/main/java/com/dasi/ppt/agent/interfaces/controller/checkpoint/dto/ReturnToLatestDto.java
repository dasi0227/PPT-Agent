package com.dasi.ppt.agent.interfaces.controller.checkpoint.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class ReturnToLatestDto {
    private String sessionId;
    @NotNull
    @PositiveOrZero
    private Integer expectedRevision;
}
