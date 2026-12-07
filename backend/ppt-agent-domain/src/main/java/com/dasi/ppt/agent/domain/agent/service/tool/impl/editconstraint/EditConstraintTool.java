package com.dasi.ppt.agent.domain.agent.service.tool.impl.editconstraint;

import com.dasi.ppt.agent.domain.agent.service.tool.Tool;
import org.springframework.stereotype.Component;

@Component("edit_constraint")
public class EditConstraintTool implements Tool<EditConstraintRequest> {

    @Override
    public ToolResponse execute(EditConstraintRequest editConstraintRequest) {
        throw new UnsupportedOperationException();
    }
}
