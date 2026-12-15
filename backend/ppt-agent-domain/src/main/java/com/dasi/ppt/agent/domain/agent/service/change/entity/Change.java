package com.dasi.ppt.agent.domain.agent.service.change.entity;

import com.dasi.ppt.agent.domain.agent.service.change.enumeration.ChangeType;
import com.dasi.ppt.agent.domain.shared.enumeration.FileType;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import tools.jackson.databind.JsonNode;

@Builder
@Getter
@AllArgsConstructor
@NoArgsConstructor
public class Change {
    private FileType fileType;
    private String slideId;
    private ChangeType changeType;
    private JsonNode details;
}
