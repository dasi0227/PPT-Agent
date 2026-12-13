package com.dasi.ppt.agent.domain.agent.service.prompt.impl;

import com.dasi.ppt.agent.domain.agent.service.prompt.PromptAssembler;
import com.dasi.ppt.agent.domain.project.model.entity.Deck;
import com.dasi.ppt.agent.domain.project.model.entity.DeckChange;
import com.dasi.ppt.agent.domain.project.model.entity.Slide;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.RequiredArgsConstructor;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.SystemMessage;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.chat.messages.part.MediaPart;
import org.springframework.ai.chat.messages.part.TextPart;
import org.springframework.ai.content.Media;
import org.springframework.stereotype.Component;
import org.springframework.util.MimeTypeUtils;
import tools.jackson.databind.ObjectMapper;

import java.util.List;
import java.util.Map;

@Component
@RequiredArgsConstructor
public class ReviewPrompt extends PromptAssembler<ReviewPrompt.Input, List<Message>> {

    private static final String REVIEWER_SYSTEM = loadFileContent("subagent/reviewer.md");

    private final ObjectMapper objectMapper;

    @Builder
    @Getter
    @AllArgsConstructor
    @NoArgsConstructor
    public static class Input {
        private List<String> userInstructions;
        private String demand;
        private List<ReviewRecord> reviewHistory;
        private Deck deck;
        private Map<String, byte[]> screenshots;
        private List<DeckChange> changes;
    }

    @Builder
    @Getter
    @AllArgsConstructor
    @NoArgsConstructor
    public static class ReviewRecord {
        private String demand;
        private String response;
    }

    @Override
    public List<Message> assemble(Input input) {
        // 1. 拼装本次 Run 的指令、审查要求、审查历史和文稿资料
        Deck deck = input.getDeck();
        String context = String.join("\n\n",
                wrapContentInTag("user_instruction", objectMapper.writeValueAsString(input.getUserInstructions())),
                wrapContentInTag("review_demand", input.getDemand()),
                wrapContentInTag("review_history", objectMapper.writeValueAsString(input.getReviewHistory())),
                "<current_sources>",
                wrapContentInTag("meta", objectMapper.writeValueAsString(deck.getMeta())),
                wrapContentInTag("constraint", objectMapper.writeValueAsString(deck.getConstraint())),
                wrapContentInTag("outline", objectMapper.writeValueAsString(deck.getOutline())));
        UserMessage.Builder userMessage = UserMessage.builder().part(TextPart.of(context));

        // 2. 按大纲顺序将每页源码与对应的原生截图放在一起
        int slideNumber = 1;
        for (Slide slide : deck.getSlides()) {
            String slideId = slide.getSlideId();
            String source = String.join("\n",
                    "\n<slide>",
                    wrapContentInTag("slide_number", Integer.toString(slideNumber++)),
                    wrapContentInTag("slide_id", slideId),
                    wrapContentInTag("spec", objectMapper.writeValueAsString(slide.getSpec())),
                    wrapContentInTag("html", slide.getHtml() == null ? "null" : slide.getHtml()),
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

        // 3. 附上本次 Run 已提交的净差异
        String changes = wrapContentInTag("diff_changes", objectMapper.writeValueAsString(input.getChanges()));
        userMessage.part(TextPart.of("\n</current_sources>\n\n" + changes));
        return List.of(SystemMessage.builder().text(REVIEWER_SYSTEM).build(), userMessage.build());
    }
}
