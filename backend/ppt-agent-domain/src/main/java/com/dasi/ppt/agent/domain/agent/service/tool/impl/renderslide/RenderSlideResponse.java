package com.dasi.ppt.agent.domain.agent.service.tool.impl.renderslide;

import com.dasi.ppt.agent.domain.agent.model.entity.PreviewAssessment;
import com.dasi.ppt.agent.domain.agent.service.tool.Tool;
import lombok.Builder;
import lombok.Getter;
import lombok.experimental.SuperBuilder;

import java.util.List;

@Getter
@SuperBuilder
public class RenderSlideResponse extends Tool.ToolResponse {

    private final byte[] screenshot;
    private final List<String> diagnostics;
    private final Preview preview;

    @Getter
    @Builder
    public static class Preview {

        private final String feedback;
        private final PreviewAssessment.Scores scores;
    }
}
