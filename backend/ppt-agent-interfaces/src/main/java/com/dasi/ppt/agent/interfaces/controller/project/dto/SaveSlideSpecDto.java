package com.dasi.ppt.agent.interfaces.controller.project.dto;

import com.dasi.ppt.agent.domain.shared.entity.Spec;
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
public class SaveSlideSpecDto {
    @NotBlank
    @Pattern(regexp = PROJECT_ID)
    private String projectId;
    @NotNull
    @Pattern(regexp = "sli_[A-Za-z0-9_-]+")
    private String slideId;
    private String baseHash;
    @NotNull
    private Spec spec;
}
