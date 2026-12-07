package com.dasi.ppt.agent.domain.agent.service.tool.impl.askuser;

import com.dasi.ppt.agent.domain.agent.service.tool.Tool;
import lombok.Getter;
import lombok.experimental.SuperBuilder;

import java.util.List;

@Getter
@SuperBuilder
public class AskUserResponse extends Tool.ToolResponse {

    private final List<String> answers;
}
