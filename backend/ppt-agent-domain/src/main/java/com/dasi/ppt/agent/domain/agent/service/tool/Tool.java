package com.dasi.ppt.agent.domain.agent.service.tool;

import com.dasi.ppt.agent.domain.agent.service.tool.Tool.ToolRequest;
import com.dasi.ppt.agent.domain.agent.service.tool.ToolExecutor.ToolContext;
import com.dasi.ppt.agent.domain.agent.service.interaction.enumeration.InteractionDecision;
import com.dasi.ppt.agent.domain.agent.service.tool.enumeration.ToolError;
import com.dasi.ppt.agent.domain.agent.service.tool.enumeration.ToolStatus;
import com.fasterxml.jackson.annotation.JsonIgnore;
import lombok.*;
import lombok.experimental.SuperBuilder;
import org.springframework.ai.content.Media;

public interface Tool<R extends ToolRequest> {

    /** 执行工具并返回结果。 */
    ToolResponse execute(R toolRequest);

    @Data
    @SuperBuilder
    @AllArgsConstructor
    @NoArgsConstructor
    class ToolRequest {
        private ToolContext toolContext;
    }

    @Data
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
        @JsonIgnore
        private Media media;
    }

}
