package com.dasi.ppt.agent.domain.agent.service.hook.entity;

import com.dasi.ppt.agent.domain.agent.service.tool.enumeration.ToolType;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.util.Set;

@Builder
@Getter
@AllArgsConstructor
@NoArgsConstructor
public class BeforeModelCallResult {
    private Set<ToolType> tools;
}
