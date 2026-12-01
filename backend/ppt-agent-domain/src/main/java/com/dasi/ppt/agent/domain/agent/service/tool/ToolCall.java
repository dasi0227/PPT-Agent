package com.dasi.ppt.agent.domain.agent.service.tool;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Builder
@Getter
@AllArgsConstructor
@NoArgsConstructor
public class ToolCall {
    private String toolCallId;
    private String toolName;
    private String arguments;
}
