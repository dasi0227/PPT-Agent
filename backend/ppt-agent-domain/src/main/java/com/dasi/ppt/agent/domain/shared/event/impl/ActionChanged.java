package com.dasi.ppt.agent.domain.shared.event.impl;

import com.dasi.ppt.agent.domain.shared.event.Event;
import lombok.Builder;
import lombok.Getter;

@Getter
@Builder
public class ActionChanged {
    private String actionId;

    public static Event<ActionChanged> event(String actionId) {
        return Event.<ActionChanged>builder()
                .name("action_changed")
                .data(ActionChanged.builder()
                        .actionId(actionId)
                        .build())
                .build();
    }
}
