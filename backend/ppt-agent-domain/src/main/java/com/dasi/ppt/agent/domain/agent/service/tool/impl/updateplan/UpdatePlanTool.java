package com.dasi.ppt.agent.domain.agent.service.tool.impl.updateplan;

import com.dasi.ppt.agent.domain.agent.service.tool.Tool;
import org.springframework.stereotype.Component;

@Component("update_plan")
public class UpdatePlanTool implements Tool<UpdatePlanRequest> {

    @Override
    public ToolResponse execute(UpdatePlanRequest updatePlanRequest) {
        throw new UnsupportedOperationException();
    }
}
