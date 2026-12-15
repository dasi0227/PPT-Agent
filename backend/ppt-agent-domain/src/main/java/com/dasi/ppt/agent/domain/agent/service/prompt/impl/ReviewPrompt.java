package com.dasi.ppt.agent.domain.agent.service.prompt.impl;

import com.dasi.ppt.agent.domain.agent.service.prompt.PromptAssembler;
import com.dasi.ppt.agent.domain.agent.service.change.entity.Change;
import com.dasi.ppt.agent.domain.agent.service.change.enumeration.DiffType;
import com.dasi.ppt.agent.domain.shared.entity.Deck;
import com.dasi.ppt.agent.domain.shared.entity.Deck.Slide;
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
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;

import java.util.List;
import java.util.Map;

@Component
public class ReviewPrompt extends PromptAssembler<ReviewPrompt.Input, List<Message>> {

    private final String REVIEWER_SYSTEM = loadFileContent("subagent/reviewer.md");

    public ReviewPrompt(ObjectMapper objectMapper) {
        super(objectMapper);
    }

    @Builder
    @Getter
    @AllArgsConstructor
    @NoArgsConstructor
    public static class Input {
        private Deck deck;
        private String demand;
        private Map<String, Change> fileChanges;
        private List<String> userInstructions;
        private List<ReviewRecord> reviewHistory;
        private Map<String, byte[]> screenshots;
    }

    @Builder
    @Getter
    @AllArgsConstructor
    @NoArgsConstructor
    public static class ReviewRecord {
        private String request;
        private String response;
    }

    @Override
    public List<Message> assemble(Input input) {
        // 1. 拼装本次 Run 的指令、审查要求、审查历史和文稿资料
        Deck deck = input.getDeck();
        String context = String.join("\n\n",
                wrap("user_instruction", objectMapper.writeValueAsString(input.getUserInstructions())),
                wrap("review_demand", input.getDemand()),
                wrap("review_history", objectMapper.writeValueAsString(input.getReviewHistory())),
                "<current_sources>",
                wrap("meta", objectMapper.writeValueAsString(deck.getMeta().getValue())),
                wrap("constraint", objectMapper.writeValueAsString(deck.getConstraint().getValue())),
                wrap("outline", objectMapper.writeValueAsString(deck.getOutline().getValue())));
        UserMessage.Builder userMessage = UserMessage.builder().part(TextPart.of(context));

        // 2. 按大纲顺序将每页源码与对应的原生截图放在一起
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

        // 3. 为本轮净差异补充文稿路径与差异格式
        ArrayNode changes = objectMapper.createArrayNode();
        input.getFileChanges().forEach((fileName, change) -> {
            ObjectNode item = objectMapper.valueToTree(change);
            item.put("path", fileName);
            item.put("diff_type", DiffType.fromFileType(change.getFileType()).getValue());
            changes.add(item);
        });
        userMessage.part(TextPart.of("\n</current_sources>\n\n" + wrap("diff_changes", changes.toString())));
        return List.of(SystemMessage.builder().text(REVIEWER_SYSTEM).build(), userMessage.build());
    }
}
