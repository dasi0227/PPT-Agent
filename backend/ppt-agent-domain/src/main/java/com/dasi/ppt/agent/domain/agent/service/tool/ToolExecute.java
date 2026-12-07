package com.dasi.ppt.agent.domain.agent.service.tool;

import com.dasi.ppt.agent.domain.agent.service.run.RunState;
import com.dasi.ppt.agent.domain.agent.service.tool.enumeration.ToolType;
import lombok.*;
import org.springframework.ai.chat.messages.part.MessagePart;

import java.util.List;
import java.util.Set;

public interface ToolExecute {

    ToolResult execute(ToolCall toolCall, ToolContext toolContext);

    @Data
    @Builder
    @AllArgsConstructor
    @NoArgsConstructor
    class ToolCall {
        private String toolCallId;
        private String toolName;
        private String arguments;
    }

    @Data
    @Builder
    @AllArgsConstructor
    @NoArgsConstructor
    class ToolContext {
        private String projectId;
        private RunState runState;
        private Set<ToolType> visibleTools;
    }

    @Data
    @Builder
    @AllArgsConstructor
    @NoArgsConstructor
    class ToolResult {
        private boolean success;
        private List<MessagePart> messages;
    }
}
