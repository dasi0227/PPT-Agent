package com.dasi.ppt.agent.domain.shared.event.impl;

import com.dasi.ppt.agent.domain.shared.enumeration.RunActivity;
import com.dasi.ppt.agent.domain.shared.event.Event;
import lombok.Builder;
import lombok.Getter;

@Getter
@Builder
public class RunChanged {
    private String runId;
    private RunActivity activity;

    public static Event<RunChanged> event(String runId) {
        return event(runId, null);
    }

    public static Event<RunChanged> event(String runId, RunActivity activity) {
        return Event.<RunChanged>builder()
                .name("run_changed")
                .data(RunChanged.builder()
                        .runId(runId)
                        .activity(activity)
                        .build())
                .build();
    }
}
