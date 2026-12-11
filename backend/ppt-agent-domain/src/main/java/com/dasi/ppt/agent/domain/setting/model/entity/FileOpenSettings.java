package com.dasi.ppt.agent.domain.setting.model.entity;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Builder
@Data
@AllArgsConstructor
@NoArgsConstructor
public class FileOpenSettings {

    public static final String SYSTEM_OPEN = "system";
    public static final String INHERIT_OPEN = "inherit";

    private String defaultOpen;
    private String jsonOpen;
    private String htmlOpen;
    private List<String> customApps;
}
