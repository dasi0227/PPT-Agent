package com.dasi.ppt.agent.domain.agent.service.prompt;

import com.dasi.ppt.agent.domain.agent.model.entity.SessionMessage;
import com.dasi.ppt.agent.domain.agent.model.enumeration.MessageType;
import com.dasi.ppt.agent.domain.shared.entity.Deck;
import com.dasi.ppt.agent.domain.shared.entity.Deck.Slide;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.SystemMessage;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.core.io.ClassPathResource;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.stream.Collectors;

@RequiredArgsConstructor(access = AccessLevel.PROTECTED)
public abstract class PromptAssembler<I, O> {

    protected final ObjectMapper objectMapper;

    public abstract O assemble(I input);

    protected String loadFileContent(String filePath) {
        try {
            String markdown = new ClassPathResource("prompts/" + filePath).getContentAsString(StandardCharsets.UTF_8);
            // 跳过两行 --- 之间的 YAML 头部
            return markdown.split("(?m)^---$", 3)[2].strip();
        } catch (IOException ex) {
            throw new UncheckedIOException(ex);
        }
    }

    protected String wrap(String tag, String content) {
        if (content == null) return "";
        return "<" + tag + ">\n" + content + "\n</" + tag + ">";
    }

    protected List<Message> buildMessages(String system, String... blocks) {
        String user = Arrays.stream(blocks).filter(block -> !block.isEmpty()).collect(Collectors.joining("\n\n"));
        return List.of(SystemMessage.builder().text(system).build(), UserMessage.builder().text(user).build());
    }

    // 组装交互历史
    protected String formatDialogue(List<SessionMessage> history) {
        StringJoiner payload = new StringJoiner("\n");
        for (SessionMessage message : history) {
            JsonNode content = message.getContent();
            if (message.getMessageType() == MessageType.INSTRUCTION && message.getInstructionStatus().isSent() && message.getInstructionDecision().isAllowed()) {
                payload.add(wrap("user", content.required("text").asString()));
            } else if (message.getMessageType() == MessageType.RESPONSE) {
                payload.add(wrap("assistant", content.asString()));
            }
        }
        return payload.toString();
    }

    // 组装项目文档
    protected String formatDeck(Deck deck) {
        StringJoiner payload = new StringJoiner("\n");
        payload.add(wrap("meta", objectMapper.writeValueAsString(deck.getMeta().getContent())))
                .add(wrap("constraint", objectMapper.writeValueAsString(deck.getConstraint().getContent())))
                .add(wrap("outline", objectMapper.writeValueAsString(deck.getOutline().getContent())));
        for (Slide slide : deck.getSlides()) {
            String page = String.join("\n",
                    wrap("slide_id", slide.getSlideId()),
                    wrap("spec", objectMapper.writeValueAsString(slide.getSpec().getContent())),
                    wrap("html", String.valueOf(slide.getHtml().getContent())));
            payload.add(wrap("slide", page));
        }
        return payload.toString();
    }

    // 组装：已接受的用户指令，进度说明，工具调用及对应结果，最终回复
    protected String formatSession(List<SessionMessage> history) {
        // 1. 按 Run 和调用 ID 匹配工具调用与结果
        Set<Map.Entry<String, String>> calls = new HashSet<>();
        Set<Map.Entry<String, String>> results = new HashSet<>();
        for (SessionMessage message : history) {
            if (message.getMessageType() == MessageType.TOOL_CALL) {
                calls.add(Map.entry(message.getRunId(), message.getToolCallId()));
            } else if (message.getMessageType() == MessageType.TOOL_RESULT) {
                results.add(Map.entry(message.getRunId(), message.getToolCallId()));
            }
        }
        calls.retainAll(results);

        // 2. 按原顺序组装消息，跳过未配对的工具调用和结果
        ArrayNode messages = objectMapper.createArrayNode();
        for (SessionMessage message : history) {
            MessageType type = message.getMessageType();
            if (type == MessageType.THINKING || type == MessageType.SUMMARY) {
                continue;
            }
            if (type == MessageType.INSTRUCTION && (!message.getInstructionStatus().isSent()
                    || message.getInstructionDecision() == null || !message.getInstructionDecision().isAllowed())) {
                continue;
            }
            String toolCallId = message.getToolCallId();
            if (toolCallId != null && !calls.contains(Map.entry(message.getRunId(), toolCallId))) {
                continue;
            }
            ObjectNode item = messages.addObject().put("type", type.getValue());
            if (toolCallId != null) {
                item.put("tool_call_id", toolCallId);
            }
            item.set("content", message.getContent());
        }
        return messages.toString();
    }
}
