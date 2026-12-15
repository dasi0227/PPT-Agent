package com.dasi.ppt.agent.domain.shared.entity;

import com.dasi.ppt.agent.domain.agent.service.action.entity.ActionRecord;
import com.dasi.ppt.agent.domain.agent.service.run.entity.RunScope;
import com.dasi.ppt.agent.domain.agent.service.run.entity.RunStat;
import com.dasi.ppt.agent.domain.agent.service.run.enumeration.RunMode;
import com.dasi.ppt.agent.domain.agent.service.run.enumeration.RunStatus;
import com.dasi.ppt.agent.domain.agent.service.change.entity.Change;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import tools.jackson.databind.JsonNode;

import java.util.List;
import java.util.Map;

@Builder
@Getter
@AllArgsConstructor
@NoArgsConstructor
public class CheckpointSnapshot {
    private String title;
    private Plan plan;
    private List<RunSnapshot> runs;
    private List<SessionMessage> sessionMessages;
    private List<ActionRecord> actions;
    private Map<String, byte[]> files;
    private JsonNode input;

    @Builder
    @Getter
    @AllArgsConstructor
    @NoArgsConstructor
    public static class RunSnapshot {
        private String id;
        private String sessionId;
        private String model;
        private RunMode runMode;
        private RunScope runScope;
        private RunStatus runStatus;
        private String responseMessageId;
        private RunStat runStat;
        private List<Change> changes;
        private Map<String, String> error;
        private long createdAt;
        private long updatedAt;
    }
}
