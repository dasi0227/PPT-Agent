package com.dasi.ppt.agent.domain.agent.service.tool;

import com.dasi.ppt.agent.domain.agent.service.tool.Tool.ToolRequest;
import com.dasi.ppt.agent.domain.agent.service.tool.ToolExecute.ToolContext;
import com.dasi.ppt.agent.domain.agent.service.tool.enumeration.ToolDecision;
import com.dasi.ppt.agent.domain.agent.service.tool.enumeration.ToolError;
import com.dasi.ppt.agent.domain.agent.service.tool.enumeration.ToolStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

public interface Tool<R extends ToolRequest> {

    ToolResponse execute(R toolRequest);

    @Data
    @Builder
    @AllArgsConstructor
    @NoArgsConstructor
    class ToolRequest {
        private ToolContext toolContext;
    }

    @Data
    @Builder
    @AllArgsConstructor
    @NoArgsConstructor
    class ToolResponse {
        private ToolStatus toolStatus;
        private ToolDecision toolDecision;
        private ToolError toolError;
        private String reason;
        private String correction;
        private String feedback;
    }

}
