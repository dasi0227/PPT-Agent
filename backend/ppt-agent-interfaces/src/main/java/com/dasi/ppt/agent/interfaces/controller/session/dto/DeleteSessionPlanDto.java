package com.dasi.ppt.agent.interfaces.controller.session.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class DeleteSessionPlanDto {
    private String sessionId;
    private String expectedRevision;
}
