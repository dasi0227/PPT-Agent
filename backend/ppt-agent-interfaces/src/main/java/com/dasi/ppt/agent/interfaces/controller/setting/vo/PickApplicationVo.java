package com.dasi.ppt.agent.interfaces.controller.setting.vo;

import lombok.Builder;
import lombok.Getter;

import java.nio.file.Path;

@Builder
@Getter
public class PickApplicationVo {
    private String path;

    public static PickApplicationVo toVo(Path path) {
        return PickApplicationVo.builder()
                .path(path == null ? null : path.toString())
                .build();
    }
}
