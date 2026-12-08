package com.dasi.ppt.agent.domain.agent.service.tool;

import com.dasi.ppt.agent.domain.agent.service.tool.Tool.ToolRequest;
import com.dasi.ppt.agent.domain.agent.service.tool.ToolExecute.ToolContext;
import com.dasi.ppt.agent.domain.agent.service.tool.enumeration.ToolDecision;
import com.dasi.ppt.agent.domain.agent.service.tool.enumeration.ToolError;
import com.dasi.ppt.agent.domain.agent.service.tool.enumeration.ToolStatus;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

public interface Tool<R extends ToolRequest> {

    ToolResponse execute(R toolRequest);

    @Data
    @SuperBuilder
    @AllArgsConstructor
    @NoArgsConstructor
    class ToolRequest {
        private String toolCallId;
        private ToolContext toolContext;
    }

    @Data
    @SuperBuilder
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
