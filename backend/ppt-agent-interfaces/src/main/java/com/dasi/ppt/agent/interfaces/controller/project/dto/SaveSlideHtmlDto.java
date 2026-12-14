package com.dasi.ppt.agent.interfaces.controller.project.dto;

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
public class SaveSlideHtmlDto {
    @NotBlank
    @Pattern(regexp = "[a-zA-Z0-9_-]+")
    private String projectId;
    @NotNull
    @Pattern(regexp = "sli_[A-Za-z0-9_-]+")
    private String slideId;
    private String baseHash;
    @NotNull
    private String html;
}
