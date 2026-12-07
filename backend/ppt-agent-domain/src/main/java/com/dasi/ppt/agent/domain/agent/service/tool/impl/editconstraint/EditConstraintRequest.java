package com.dasi.ppt.agent.domain.agent.service.tool.impl.editconstraint;

import com.dasi.ppt.agent.domain.agent.service.tool.Tool;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Getter;
import lombok.experimental.SuperBuilder;

import java.util.List;

@Getter
@SuperBuilder
public class EditConstraintRequest extends Tool.ToolRequest {

    @JsonProperty("type")
    private final String constraintType;
    private final List<String> prohibitions;
    private final List<String> requirements;
}
