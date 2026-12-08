package com.dasi.ppt.agent.interfaces.controller.file.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.springframework.web.bind.annotation.BindParam;
import org.springframework.web.multipart.MultipartFile;

@Getter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UploadAttachmentDto {

    @NotBlank
    @BindParam("project_id")
    private String projectId;

    @NotNull
    private MultipartFile file;
}
