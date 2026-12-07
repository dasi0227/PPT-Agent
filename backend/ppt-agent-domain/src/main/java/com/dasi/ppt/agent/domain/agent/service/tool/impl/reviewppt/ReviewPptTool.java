package com.dasi.ppt.agent.domain.agent.service.tool.impl.reviewppt;

import com.dasi.ppt.agent.domain.agent.service.tool.Tool;
import org.springframework.stereotype.Component;

@Component("review_ppt")
public class ReviewPptTool implements Tool<ReviewPptRequest> {

    @Override
    public ToolResponse execute(ReviewPptRequest reviewPptRequest) {
        throw new UnsupportedOperationException();
    }
}
