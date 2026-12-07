package com.dasi.ppt.agent.domain.agent.service.tool.impl.loadskill;

import com.dasi.ppt.agent.domain.agent.service.tool.Tool;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

@Getter
@SuperBuilder
@NoArgsConstructor(access = AccessLevel.PRIVATE)
public class LoadSkillRequest extends Tool.ToolRequest {

    @JsonProperty("skill_id")
    private String skillId;
}
