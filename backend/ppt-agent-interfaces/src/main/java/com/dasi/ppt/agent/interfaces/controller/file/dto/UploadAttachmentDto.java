package com.dasi.ppt.agent.interfaces.controller.file.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.springframework.web.bind.annotation.BindParam;
import org.springframework.web.multipart.MultipartFile;

import static com.dasi.ppt.agent.domain.shared.constant.SystemConstant.PROJECT_ID;

@Getter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UploadAttachmentDto {

    @NotBlank
    @Pattern(regexp = PROJECT_ID)
    @BindParam("project_id")
    private String projectId;

    @NotNull
    private MultipartFile file;
}
