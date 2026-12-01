package com.dasi.ppt.agent.domain.agent.service.tool.editconstraint;

import com.dasi.ppt.agent.domain.agent.service.tool.ToolRequest;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Getter;
import lombok.experimental.SuperBuilder;

import java.util.List;

@Getter
@SuperBuilder
public class EditConstraintRequest extends ToolRequest {

    @JsonProperty("type")
    private final String constraintType;
    private final List<String> prohibitions;
    private final List<String> requirements;
}
