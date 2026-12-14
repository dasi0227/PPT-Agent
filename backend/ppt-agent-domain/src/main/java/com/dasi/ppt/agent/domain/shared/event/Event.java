package com.dasi.ppt.agent.domain.shared.event;

import com.dasi.ppt.agent.domain.shared.enumeration.RunActivity;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import tools.jackson.databind.annotation.JsonSerialize;

import java.util.List;

public interface Event {

    /** 返回事件名称。 */
    String eventName();

    @Builder
    @Getter
    @AllArgsConstructor
    @NoArgsConstructor
    class SessionChanged implements Event {
        private String revision;
        private List<SessionChangeArea> areas;

        @Override
        public String eventName() {
            return "session_changed";
        }
    }

    @Builder
    @Getter
    @AllArgsConstructor
    @NoArgsConstructor
    class ProjectChanged implements Event {
        private List<ProjectChangeArea> areas;

        @Override
        public String eventName() {
            return "project_changed";
        }
    }

    @Builder
    @Getter
    @AllArgsConstructor
    @NoArgsConstructor
    class RunProgress implements Event {
        private String runId;
        private RunActivity activity;
        private String commentary;

        @Override
        public String eventName() {
            return "progress";
        }
    }

    @Builder
    @Getter
    @AllArgsConstructor
    @NoArgsConstructor
    class InteractionChanged implements Event {
        private String runId;

        @Override
        public String eventName() {
            return "interaction";
        }
    }

    @Builder
    @Getter
    @AllArgsConstructor
    @NoArgsConstructor
    class ActionProgress implements Event {
        private String id;
        private int phase;

        @Override
        public String eventName() {
            return "command_progress";
        }
    }

    @Builder
    @NoArgsConstructor
    @JsonSerialize
    class Reset implements Event {
        @Override
        public String eventName() {
            return "reset";
        }
    }
}
