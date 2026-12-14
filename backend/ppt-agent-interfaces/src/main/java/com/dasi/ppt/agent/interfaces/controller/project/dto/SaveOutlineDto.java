package com.dasi.ppt.agent.interfaces.controller.project.dto;

import com.dasi.ppt.agent.domain.shared.entity.Outline;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class SaveOutlineDto {
    @NotBlank
    @Pattern(regexp = "[a-zA-Z0-9_-]+")
    private String projectId;
    private String baseHash;
    @NotNull
    private Outline outline;
}
