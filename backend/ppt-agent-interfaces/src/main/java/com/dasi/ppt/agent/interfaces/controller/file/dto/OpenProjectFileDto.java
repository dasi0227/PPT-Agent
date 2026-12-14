package com.dasi.ppt.agent.interfaces.controller.file.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

import static com.dasi.ppt.agent.domain.shared.constant.SystemConstant.PROJECT_FILE;
import static com.dasi.ppt.agent.domain.shared.constant.SystemConstant.PROJECT_ID;

@Getter
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class OpenProjectFileDto {
    @NotBlank(message = "需指定项目 ID")
    @Pattern(regexp = PROJECT_ID, message = "项目 ID 只能包含字母、数字、下划线和短横线")
    private String projectId;
    @NotNull(message = "需指定文稿文件名")
    @Pattern(regexp = PROJECT_FILE, message = "只能打开项目根目录下的文稿文件")
    private String fileName;
}
