package com.dasi.ppt.agent.domain.agent.service.prompt;

import com.dasi.ppt.agent.domain.agent.service.input.entity.InputReference;
import com.dasi.ppt.agent.domain.agent.service.input.entity.UserInstruction;
import com.dasi.ppt.agent.domain.agent.service.tool.enumeration.ToolStatus;
import com.dasi.ppt.agent.domain.shared.entity.Deck;
import com.dasi.ppt.agent.domain.shared.entity.Deck.Slide;
import com.dasi.ppt.agent.domain.shared.entity.SessionMessage;
import com.dasi.ppt.agent.domain.shared.enumeration.MessageType;
import com.dasi.ppt.agent.domain.shared.service.ImageService;
import lombok.RequiredArgsConstructor;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.SystemMessage;
import org.springframework.ai.chat.messages.ToolResponseMessage;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.chat.messages.part.MediaPart;
import org.springframework.ai.chat.messages.part.MessagePart;
import org.springframework.ai.chat.messages.part.TextPart;
import org.springframework.ai.chat.messages.part.ToolResultPart;
import org.springframework.ai.content.Media;
import org.springframework.core.io.ClassPathResource;
import org.springframework.util.MimeTypeUtils;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.stream.Collectors;

@RequiredArgsConstructor
public abstract class PromptAssembler<I, O> {

    protected final ObjectMapper objectMapper;
    private final ImageService imageService;

    /** 根据场景输入组装提示词。 */
    public abstract O assemble(I input);

    /** 加载提示词模板正文。 */
    protected String load(String filePath) {
        try {
            String markdown = new ClassPathResource("prompts/" + filePath).getContentAsString(StandardCharsets.UTF_8);
            // 跳过两行 --- 之间的 YAML 头部
            return markdown.split("(?m)^---$", 3)[2].strip();
        } catch (IOException ex) {
            throw new UncheckedIOException(ex);
        }
    }

    /** 使用指定标签包裹内容。 */
    protected String wrap(String tag, String content) {
        if (content == null) return "";
        return "<" + tag + ">\n" + content + "\n</" + tag + ">";
    }

    /** 将系统提示词和用户内容块组装为系统消息与用户消息。 */
    protected List<Message> buildMessages(String system, String... blocks) {
        String user = Arrays.stream(blocks).filter(block -> !block.isEmpty()).collect(Collectors.joining("\n\n"));
        return List.of(SystemMessage.builder().text(system).build(), UserMessage.builder().text(user).build());
    }

    /** 组装交互历史。 */
    protected String formatDialogue(List<SessionMessage> history) {
        StringJoiner payload = new StringJoiner("\n");
        for (SessionMessage message : history) {
            JsonNode content = message.getContent();
            if (message.isAcceptedInstruction()) {
                payload.add(wrap("user", UserInstruction.toPromptText(content.required("text").asString())));
            } else if (message.getMessageType() == MessageType.ASSISTANT && message.isFinalResponse()) {
                payload.add(wrap("assistant", content.asString()));
            }
        }
        return payload.toString();
    }

    /** 组装项目文档。 */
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

    /** 将单条用户指令还原为图文消息。 */
    protected UserMessage formatInstruction(String projectId, SessionMessage sessionMessage, String tag) {
        // 1. 转换正文中的行内引用，按场景标记指令
        UserInstruction userInstruction = objectMapper.treeToValue(sessionMessage.getContent(), UserInstruction.class);
        StringBuilder text = new StringBuilder();
        if (tag == null) {
            text.append(userInstruction.toPromptText());
        } else {
            text.append('<').append(tag).append(">\n").append(wrap("text", userInstruction.toPromptText()));
        }

        // 2. 按原始引用顺序插入选区和图片
        UserMessage.Builder userMessage = UserMessage.builder();
        for (InputReference inputReference : userInstruction.getReferences()) {
            if (!text.isEmpty()) text.append('\n');
            if (inputReference instanceof InputReference.DomRef domRef) {
                text.append(wrap("annotation", objectMapper.writeValueAsString(domRef)));
            } else if (inputReference instanceof InputReference.ImageRef imageRef) {
                text.append("<attachment>\n")
                        .append(wrap("attachment_id", imageRef.getAttachmentId())).append("\n")
                        .append(wrap("original_name", imageRef.getOriginalName())).append("\n");
                byte[] image = imageService.readAttachment(projectId, imageRef.getAttachmentId());
                userMessage.part(TextPart.of(text.toString()))
                        .part(MediaPart.of(Media.builder().mimeType(MimeTypeUtils.IMAGE_PNG).data(image).build()));
                text.setLength(0);
                text.append("\n</attachment>");
            }
        }
        if (tag != null) text.append("\n</").append(tag).append('>');
        return userMessage.part(TextPart.of(text.toString())).build();
    }

    /** 按上下文位置还原会话消息，仅为当前 Run 标记首条和追加指令。 */
    protected List<Message> formatSession(String projectId, List<SessionMessage> history, String currentRunId) {
        // 1.1 在过滤已压缩消息前确定当前 Run 的首条指令
        int initialSeq = currentRunId == null ? -1 : history.stream()
                .filter(message -> message.getMessageType() == MessageType.INSTRUCTION && currentRunId.equals(message.getRunId()))
                .mapToInt(SessionMessage::getSeq)
                .min().orElse(-1);

        // 1.2 保留有效对话，摘要由各场景单独组装
        List<SessionMessage> active = history.stream()
                .filter(sessionMessage -> sessionMessage.getContextPosition() != null)
                .filter(sessionMessage -> switch (sessionMessage.getMessageType()) {
                    case INSTRUCTION -> sessionMessage.isAcceptedInstruction();
                    case RUNTIME -> currentRunId != null && currentRunId.equals(sessionMessage.getRunId());
                    case ASSISTANT, TOOL_CALL -> true;
                    case TOOL_RESULT -> !ToolStatus.CANCELLED.getValue().equals(sessionMessage.getContent().required("tool_status").asString());
                    case THINKING, SUMMARY -> false;
                })
                .sorted(Comparator.comparingInt(SessionMessage::getContextPosition))
                .toList();

        List<Message> messages = new ArrayList<>();
        for (int i = 0; i < active.size(); i++) {
            SessionMessage sessionMessage = active.get(i);
            MessageType type = sessionMessage.getMessageType();
            JsonNode content = sessionMessage.getContent();

            // 2. 仅为当前 Run 的用户指令区分首条和追加
            if (type == MessageType.INSTRUCTION) {
                String tag = null;
                if (currentRunId != null && currentRunId.equals(sessionMessage.getRunId())) {
                    tag = sessionMessage.getSeq() == initialSeq ? "initial_instruction" : "supplementary_instruction";
                }
                messages.add(formatInstruction(projectId, sessionMessage, tag));
                continue;
            }

            // 3. 运行时指令与用户指令分开标记
            if (type == MessageType.RUNTIME) {
                messages.add(UserMessage.builder().text(wrap("runtime_instruction", content.asString())).build());
                continue;
            }

            // 4. 工具记录由发起调用的模型消息统一消费
            if (type != MessageType.ASSISTANT) continue;
            AssistantMessage assistantMessage;
            if (sessionMessage.getRaw() == null) {
                if (content.asString().isBlank()) continue;
                assistantMessage = AssistantMessage.builder().content(content.asString()).build();
            } else {
                MessagePart[] parts = objectMapper.treeToValue(sessionMessage.getRaw(), MessagePart[].class);
                assistantMessage = AssistantMessage.builder().parts(Arrays.asList(parts)).build();
            }
            List<AssistantMessage.ToolCall> toolCalls = assistantMessage.getToolCalls();
            if (toolCalls.isEmpty()) {
                messages.add(assistantMessage);
                continue;
            }

            // 4.1 只配对同一 Run 中紧随本次输出的工具调用与后续结果
            Set<String> calls = new HashSet<>();
            Map<String, SessionMessage> results = new HashMap<>();
            while (i + 1 < active.size()) {
                SessionMessage toolMessage = active.get(i + 1);
                if (!sessionMessage.getRunId().equals(toolMessage.getRunId())) break;
                if (toolMessage.getMessageType() == MessageType.TOOL_CALL) {
                    calls.add(toolMessage.getToolCallId());
                } else if (toolMessage.getMessageType() == MessageType.TOOL_RESULT) {
                    if (calls.contains(toolMessage.getToolCallId())) results.put(toolMessage.getToolCallId(), toolMessage);
                } else {
                    break;
                }
                i++;
            }

            // 4.2 工具取消或结果未配齐时只保留模型正文，避免发送悬空调用
            if (toolCalls.stream().anyMatch(toolCall -> !results.containsKey(toolCall.id()))) {
                if (!content.asString().isBlank()) {
                    messages.add(AssistantMessage.builder().content(content.asString()).build());
                }
                continue;
            }

            // 4.3 按模型声明的调用顺序组装一条工具响应，每项先放正文再放截图
            ToolResponseMessage.Builder toolResponseMessage = ToolResponseMessage.builder();
            for (AssistantMessage.ToolCall toolCall : toolCalls) {
                SessionMessage toolResult = results.get(toolCall.id());
                JsonNode output = toolResult.getContent();
                List<MessagePart> parts = new ArrayList<>();
                parts.add(TextPart.of(output.toString()));
                if (output.hasNonNull("screenshot_id")) {
                    byte[] screenshot = imageService.readScreenshot(projectId, output.required("screenshot_id").asString());
                    parts.add(MediaPart.of(Media.builder().mimeType(MimeTypeUtils.IMAGE_PNG).data(screenshot).build()));
                }
                boolean error = !ToolStatus.COMPLETED.getValue().equals(output.required("tool_status").asString());
                toolResponseMessage.result(new ToolResultPart(toolCall.id(), toolCall.name(), parts, error, null, Map.of()));
            }
            messages.add(assistantMessage);
            messages.add(toolResponseMessage.build());
        }
        return messages;
    }
}
