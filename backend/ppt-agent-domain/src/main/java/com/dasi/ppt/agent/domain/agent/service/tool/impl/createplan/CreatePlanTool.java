package com.dasi.ppt.agent.domain.agent.service.tool.impl.createplan;

import com.dasi.ppt.agent.domain.agent.service.tool.Tool;
import org.springframework.stereotype.Component;

@Component("create_plan")
public class CreatePlanTool implements Tool<CreatePlanRequest> {

    @Override
    public ToolResponse execute(CreatePlanRequest createPlanRequest) {
        throw new UnsupportedOperationException();
    }
}
