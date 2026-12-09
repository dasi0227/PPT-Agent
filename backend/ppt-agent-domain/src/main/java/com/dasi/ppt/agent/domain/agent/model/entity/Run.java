package com.dasi.ppt.agent.domain.agent.model.entity;

import com.dasi.ppt.agent.domain.agent.service.run.enumeration.RunMode;
import com.dasi.ppt.agent.domain.agent.service.run.enumeration.RunStatus;
import com.dasi.ppt.agent.domain.project.model.entity.DeckChange;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import tools.jackson.databind.JsonNode;

import java.util.List;

@Builder
@Data
@AllArgsConstructor
@NoArgsConstructor
public class Run {
    private String id;
    private String sessionId;
    private RunMode runMode;
    private String model;
    private RunScope runScope;
    private volatile RunStatus runStatus;
    private List<DeckChange> changes;
    private JsonNode error;
    @Builder.Default
    private Integer inputTokens = 0;
    @Builder.Default
    private Integer outputTokens = 0;
    @Builder.Default
    private Integer totalTokens = 0;
    @Builder.Default
    private Integer callCount = 0;
    private long activeDuration;
    private Long activeSince;
    private long createdAt;
    private long updatedAt;
}
