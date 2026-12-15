package com.dasi.ppt.agent.domain.shared.event.impl;

import com.dasi.ppt.agent.domain.shared.enumeration.SessionChangeArea;
import com.dasi.ppt.agent.domain.shared.event.Event;
import lombok.Builder;
import lombok.Getter;

import java.util.List;

@Getter
@Builder
public class SessionChanged {
    private int revision;
    private List<SessionChangeArea> areas;

    public static Event<SessionChanged> event(int revision, List<SessionChangeArea> areas) {
        return Event.<SessionChanged>builder()
                .name("session_changed")
                .data(SessionChanged.builder()
                        .revision(revision)
                        .areas(areas)
                        .build())
                .build();
    }
}
