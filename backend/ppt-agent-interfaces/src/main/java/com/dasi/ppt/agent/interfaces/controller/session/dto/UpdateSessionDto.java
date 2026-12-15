package com.dasi.ppt.agent.interfaces.controller.session.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.PositiveOrZero;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class UpdateSessionDto {
    @NotBlank
    private String sessionId;
    @NotBlank
    private String title;
    @PositiveOrZero(message = "expected_revision 需为非负整数")
    private Integer expectedRevision;
}
