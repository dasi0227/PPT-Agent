package com.dasi.ppt.agent.domain.agent.service.tool;

import com.dasi.ppt.agent.domain.agent.service.tool.Tool.ToolRequest;
import com.dasi.ppt.agent.domain.agent.service.tool.ToolExecutor.ToolContext;
import com.dasi.ppt.agent.domain.agent.service.interaction.enumeration.InteractionDecision;
import com.dasi.ppt.agent.domain.agent.service.tool.enumeration.ToolError;
import com.dasi.ppt.agent.domain.agent.service.tool.enumeration.ToolStatus;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.SuperBuilder;

public interface Tool<R extends ToolRequest> {

    /** 执行工具并返回结果。 */
    ToolResponse execute(R toolRequest);

    @Getter
    @SuperBuilder
    @AllArgsConstructor
    @NoArgsConstructor
    class ToolRequest {
        @Setter
        private ToolContext toolContext;
    }

    @Getter
    @SuperBuilder
    @AllArgsConstructor
    @NoArgsConstructor
    class ToolResponse {
        private ToolStatus toolStatus;
        private ToolError toolError;
        private InteractionDecision interactionDecision;
        private String reason;
        private String correction;
        private String feedback;
    }

}
