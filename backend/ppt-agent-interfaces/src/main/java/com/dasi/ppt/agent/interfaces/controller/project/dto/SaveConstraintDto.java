package com.dasi.ppt.agent.interfaces.controller.project.dto;

import com.dasi.ppt.agent.domain.shared.entity.Constraint;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

import static com.dasi.ppt.agent.domain.shared.constant.SystemConstant.PROJECT_ID;

@Getter
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class SaveConstraintDto {
    @NotBlank
    @Pattern(regexp = PROJECT_ID)
    private String projectId;
    private String baseHash;
    @NotNull
    private Constraint constraint;
}
