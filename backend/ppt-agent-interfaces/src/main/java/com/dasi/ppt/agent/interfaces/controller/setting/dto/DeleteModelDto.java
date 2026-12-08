package com.dasi.ppt.agent.interfaces.controller.setting.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class DeleteModelDto {
    @NotBlank(message = "删除模型需指定 id")
    private String id;
}
