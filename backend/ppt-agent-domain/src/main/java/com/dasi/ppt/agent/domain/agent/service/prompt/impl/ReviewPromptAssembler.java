package com.dasi.ppt.agent.domain.agent.service.prompt.impl;

import com.dasi.ppt.agent.domain.agent.service.prompt.PromptAssembler;
import com.dasi.ppt.agent.domain.agent.service.tool.impl.ReviewPpt;
import lombok.RequiredArgsConstructor;
import org.springframework.ai.chat.messages.Message;
import org.springframework.core.io.ResourceLoader;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
@RequiredArgsConstructor
public class ReviewPromptAssembler implements PromptAssembler<ReviewPpt.Input, List<Message>> {

    private final ResourceLoader resourceLoader;

    @Override
    public List<Message> assemble(ReviewPpt.Input reviewInput) {
        throw new UnsupportedOperationException();
    }
}
