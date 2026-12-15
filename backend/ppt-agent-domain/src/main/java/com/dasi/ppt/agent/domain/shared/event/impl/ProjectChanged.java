package com.dasi.ppt.agent.domain.shared.event.impl;

import com.dasi.ppt.agent.domain.shared.enumeration.ProjectChangeArea;
import com.dasi.ppt.agent.domain.shared.event.Event;
import lombok.Builder;
import lombok.Getter;

import java.util.List;

@Getter
@Builder
public class ProjectChanged {
    private List<ProjectChangeArea> areas;

    public static Event<ProjectChanged> event(List<ProjectChangeArea> areas) {
        return Event.<ProjectChanged>builder()
                .name("project_changed")
                .data(ProjectChanged.builder()
                        .areas(areas)
                        .build())
                .build();
    }
}
