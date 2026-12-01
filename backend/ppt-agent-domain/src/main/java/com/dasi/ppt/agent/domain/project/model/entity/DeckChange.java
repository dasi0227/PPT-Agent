package com.dasi.ppt.agent.domain.project.model.entity;

import com.dasi.ppt.agent.domain.project.model.enumeration.ChangeStatus;
import com.dasi.ppt.agent.domain.project.model.enumeration.DiffType;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import tools.jackson.databind.JsonNode;

@Builder
@Getter
@AllArgsConstructor
@NoArgsConstructor
public class DeckChange {
    private ChangeTarget target;
    private ChangeStatus changeStatus;
    private DiffType diffType;
    private JsonNode details;
}
