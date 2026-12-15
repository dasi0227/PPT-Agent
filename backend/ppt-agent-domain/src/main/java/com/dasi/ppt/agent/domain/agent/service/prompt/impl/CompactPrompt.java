package com.dasi.ppt.agent.domain.agent.service.prompt.impl;

import com.dasi.ppt.agent.domain.shared.entity.SessionMessage;
import com.dasi.ppt.agent.domain.agent.service.prompt.PromptAssembler;
import com.dasi.ppt.agent.domain.shared.service.ImageService;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.SystemMessage;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

import java.util.ArrayList;
import java.util.List;

@Component
public class CompactPrompt extends PromptAssembler<CompactPrompt.Input, List<Message>> {

    private final String ACTION_COMPACT = load("action/compact.md");

    public CompactPrompt(ObjectMapper objectMapper, ImageService imageService) {
        super(objectMapper, imageService);
    }

    @Builder
    @Getter
    @AllArgsConstructor
    @NoArgsConstructor
    public static class Input {
        private String projectId;                           // 项目 ID
        private String previousSummary;                     // 上次压缩生成的摘要
        private List<SessionMessage> compressibleContext;   // 待压缩的消息
        private List<SessionMessage> retainedContext;       // 要保留的消息
    }

    @Override
    public List<Message> assemble(Input input) {
        // 1. 组装压缩任务和上次摘要
        List<Message> messages = new ArrayList<>();
        messages.add(SystemMessage.builder().text(ACTION_COMPACT).build());
        String summary = wrap("previous_summary", input.getPreviousSummary());
        String context = (summary.isEmpty() ? "" : summary + "\n\n") + "<compressed_context>";

        // 2. 分组回放原生消息，压缩材料不标记当前 Run
        messages.add(UserMessage.builder().text(context).build());
        messages.addAll(formatSession(input.getProjectId(), input.getCompressibleContext(), null));
        messages.add(UserMessage.builder().text("</compressed_context>\n\n<retained_context>").build());
        messages.addAll(formatSession(input.getProjectId(), input.getRetainedContext(), null));
        messages.add(UserMessage.builder().text("</retained_context>").build());
        return messages;
    }
}
