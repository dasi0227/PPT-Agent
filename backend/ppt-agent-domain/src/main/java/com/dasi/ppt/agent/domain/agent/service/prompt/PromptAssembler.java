package com.dasi.ppt.agent.domain.agent.service.prompt;

import com.dasi.ppt.agent.domain.shared.entity.SessionMessage;
import com.dasi.ppt.agent.domain.shared.enumeration.MessageType;
import com.dasi.ppt.agent.domain.shared.entity.Deck;
import com.dasi.ppt.agent.domain.shared.entity.Deck.Slide;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.SystemMessage;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.chat.messages.part.MessagePart;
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
            if (message.isAcceptedInstruction()) {
                payload.add(wrap("user", content.required("text").asString()));
            } else if (message.getMessageType() == MessageType.ASSISTANT && message.isFinalResponse()) {
                payload.add(wrap("assistant", content.asString()));
            }
        }
        return payload.toString();
    }

    // 组装项目文档
    protected String formatDeck(Deck deck) {
        StringJoiner payload = new StringJoiner("\n");
        payload.add(wrap("meta", objectMapper.writeValueAsString(deck.getMeta().getValue())))
                .add(wrap("constraint", objectMapper.writeValueAsString(deck.getConstraint().getValue())))
                .add(wrap("outline", objectMapper.writeValueAsString(deck.getOutline().getValue())));
        for (Slide slide : deck.getSlides()) {
            String page = String.join("\n",
                    wrap("slide_id", slide.getSlideId()),
                    wrap("spec", objectMapper.writeValueAsString(slide.getSpec().getValue())),
                    wrap("html", String.valueOf(slide.getHtml().getValue())));
            payload.add(wrap("slide", page));
        }
        return payload.toString();
    }

    // 从同一次模型输出还原有序分段，保留与工具调用绑定的协议载荷
    protected AssistantMessage restoreAssistant(SessionMessage message) {
        if (message.getRaw() == null) {
            return AssistantMessage.builder().content(message.getContent().asString()).build();
        }
        MessagePart[] parts = objectMapper.treeToValue(message.getRaw(), MessagePart[].class);
        return AssistantMessage.builder().parts(Arrays.asList(parts)).build();
    }

    // 组装已接受的用户指令、模型正文和完整的工具调用与结果
    protected String formatSession(List<SessionMessage> history) {
        // 1. 按 Run 和调用 ID 匹配工具调用与后续结果
        Set<Map.Entry<String, String>> calls = new HashSet<>();
        Set<Map.Entry<String, String>> results = new HashSet<>();
        for (SessionMessage message : history) {
            if (message.getMessageType() == MessageType.TOOL_CALL) {
                calls.add(Map.entry(message.getRunId(), message.getToolCallId()));
            } else if (message.getMessageType() == MessageType.TOOL_RESULT) {
                Map.Entry<String, String> key = Map.entry(message.getRunId(), message.getToolCallId());
                if (calls.contains(key)) results.add(key);
            }
        }

        // 2. 同一次输出中任一工具未配对时，排除该轮工具记录，保留模型正文
        for (SessionMessage message : history) {
            if (message.getMessageType() == MessageType.ASSISTANT && message.getRaw() != null) {
                List<Map.Entry<String, String>> round = restoreAssistant(message).getToolCalls().stream()
                        .map(call -> Map.entry(message.getRunId(), call.id())).toList();
                if (!results.containsAll(round)) results.removeAll(round);
            }
        }

        // 3. 按原顺序保留中间回复和最终回复，纯工具调用不生成空正文
        ArrayNode messages = objectMapper.createArrayNode();
        for (SessionMessage message : history) {
            MessageType type = message.getMessageType();
            String toolCallId = message.getToolCallId();
            boolean include = switch (type) {
                case INSTRUCTION -> message.isAcceptedInstruction();
                case ASSISTANT -> !message.getContent().asString().isBlank();
                case TOOL_CALL, TOOL_RESULT -> results.contains(Map.entry(message.getRunId(), toolCallId));
                case RUNTIME, THINKING, SUMMARY -> false;
            };
            if (!include) continue;
            ObjectNode item = messages.addObject().put("type", type.getValue());
            if (toolCallId != null) {
                item.put("tool_call_id", toolCallId);
            }
            item.set("content", message.getContent());
        }
        return messages.toString();
    }
}
