package com.dasi.ppt.agent.domain.agent.service.prompt.impl;

import com.dasi.ppt.agent.domain.agent.service.change.entity.Change;
import com.dasi.ppt.agent.domain.agent.service.input.enumeration.InstructionStatus;
import com.dasi.ppt.agent.domain.agent.service.prompt.PromptAssembler;
import com.dasi.ppt.agent.domain.agent.service.tool.enumeration.ToolStatus;
import com.dasi.ppt.agent.domain.agent.service.tool.enumeration.ToolType;
import com.dasi.ppt.agent.domain.shared.entity.Deck;
import com.dasi.ppt.agent.domain.shared.entity.Deck.Slide;
import com.dasi.ppt.agent.domain.shared.entity.SessionMessage;
import com.dasi.ppt.agent.domain.shared.enumeration.IntentDecision;
import com.dasi.ppt.agent.domain.shared.enumeration.MessageType;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.SystemMessage;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.chat.messages.part.MediaPart;
import org.springframework.ai.chat.messages.part.TextPart;
import org.springframework.ai.content.Media;
import org.springframework.stereotype.Component;
import org.springframework.util.MimeTypeUtils;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Component
public class ReviewPrompt extends PromptAssembler<ReviewPrompt.Input, List<Message>> {

    private final String REVIEWER_SYSTEM = load("subagent/reviewer.md");

    public ReviewPrompt(ObjectMapper objectMapper) {
        super(objectMapper);
    }

    @Builder
    @Getter
    @AllArgsConstructor
    @NoArgsConstructor
    public static class Input {
        private Deck deck;                          // 文稿文件
        private String demand;                      // 审查要求
        private List<SessionMessage> history;       // 对话历史
        private Map<String, Change> fileChanges;    // 净变更
        private Map<String, byte[]> screenshots;    // 渲染截图
    }

    @Builder
    @Getter
    private static class ReviewRecord {
        private String request;                     // 审查要求
        private String response;                    // 审查结果
    }

    /** 判断本次审查是否包含该用户指令。 */
    public static boolean includesUserInstruction(SessionMessage sessionMessage) {
        IntentDecision decision = sessionMessage.getIntentDecision();
        return sessionMessage.getMessageType() == MessageType.INSTRUCTION
                && sessionMessage.getInstructionStatus() == InstructionStatus.SENT
                && (decision == null || decision.isAllowed());
    }

    @Override
    public List<Message> assemble(Input input) {
        // 1. 从本 Run 的完整历史中提取用户指令和已完成的审查
        List<Message> messages = new ArrayList<>();
        messages.add(SystemMessage.builder().text(REVIEWER_SYSTEM).build());
        Map<String, String> reviewArguments = new HashMap<>();
        List<ReviewRecord> reviewHistory = new ArrayList<>();
        for (SessionMessage sessionMessage : input.getHistory()) {
            // 1.1 按发送顺序还原用户指令，保留已压缩的指令
            if (includesUserInstruction(sessionMessage)) {
                messages.add(formatInstruction(sessionMessage, "user_instruction"));
                continue;
            }

            // 1.2 按调用 ID 配对，仅解析已完成审查的参数
            MessageType messageType = sessionMessage.getMessageType();
            JsonNode content = sessionMessage.getContent();
            String toolCallId = sessionMessage.getToolCallId();
            if (messageType == MessageType.TOOL_CALL && ToolType.REVIEW_DECK.getValue().equals(content.path("name").asString(""))) {
                reviewArguments.put(toolCallId, content.path("arguments").asString(""));
            } else if (messageType == MessageType.TOOL_RESULT && reviewArguments.containsKey(toolCallId)
                    && ToolStatus.COMPLETED.getValue().equals(content.path("tool_status").asString(""))) {
                JsonNode arguments = objectMapper.readTree(reviewArguments.get(toolCallId));
                reviewHistory.add(ReviewRecord.builder()
                        .request(arguments.path("review_instruction").asString(""))
                        .response(content.path("result").asString(""))
                        .build());
            }
        }

        // 2. 拼装审查要求、审查历史和文稿资料
        Deck deck = input.getDeck();
        String context = String.join("\n\n",
                wrap("review_instruction", input.getDemand()),
                wrap("review_history", objectMapper.writeValueAsString(reviewHistory)),
                "<current_sources>",
                wrap("meta", objectMapper.writeValueAsString(deck.getMeta().getValue())),
                wrap("constraint", objectMapper.writeValueAsString(deck.getConstraint().getValue())),
                wrap("outline", objectMapper.writeValueAsString(deck.getOutline().getValue())));
        UserMessage.Builder userMessage = UserMessage.builder().part(TextPart.of(context));

        // 3. 按大纲顺序将每页源码与对应的原生截图放在一起
        int slideNumber = 1;
        for (Slide slide : deck.getSlides()) {
            String slideId = slide.getSlideId();
            String source = String.join("\n",
                    "\n<slide>",
                    wrap("slide_number", Integer.toString(slideNumber++)),
                    wrap("slide_id", slideId),
                    wrap("spec", objectMapper.writeValueAsString(slide.getSpec().getValue())),
                    wrap("html", String.valueOf(slide.getHtml().getValue())),
                    "<screenshot>\n");
            byte[] screenshotBytes = input.getScreenshots().get(slideId);
            if (screenshotBytes != null) {
                Media screenshot = Media.builder()
                        .mimeType(MimeTypeUtils.IMAGE_PNG)
                        .data(screenshotBytes)
                        .build();
                userMessage.part(TextPart.of(source))
                        .part(MediaPart.of(screenshot))
                        .part(TextPart.of("\n</screenshot>\n</slide>"));
            } else {
                userMessage.part(TextPart.of(source + "null\n</screenshot>\n</slide>"));
            }
        }

        // 4. 追加本轮文件净变更
        userMessage.part(TextPart.of("\n</current_sources>\n\n" + wrap("file_changes", objectMapper.writeValueAsString(input.getFileChanges().values()))));
        messages.add(userMessage.build());
        return messages;
    }
}
