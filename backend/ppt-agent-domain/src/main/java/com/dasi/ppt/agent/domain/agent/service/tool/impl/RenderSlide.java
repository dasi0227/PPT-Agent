package com.dasi.ppt.agent.domain.agent.service.tool.impl;

import com.dasi.ppt.agent.domain.agent.model.entity.PreviewAssessment;
import com.dasi.ppt.agent.domain.agent.service.tool.Tool;
import com.dasi.ppt.agent.domain.project.model.entity.Constraint;
import com.dasi.ppt.agent.domain.project.model.entity.Meta;
import com.dasi.ppt.agent.domain.project.model.entity.Spec;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.RequiredArgsConstructor;
import lombok.experimental.SuperBuilder;
import org.springframework.stereotype.Component;

import java.util.List;

@Component("render_slide")
@RequiredArgsConstructor
public class RenderSlide implements Tool<RenderSlide.Request> {

    @Override
    public Response execute(Request request) {
        throw new UnsupportedOperationException();
    }

    @Getter
    @SuperBuilder
    public static class Request extends Tool.ToolRequest {
        private final String slideId;
        private final Boolean assessQuality;
    }

    @Getter
    @SuperBuilder
    public static class Response extends Tool.ToolResponse {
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

    @Builder
    @Getter
    @AllArgsConstructor
    @NoArgsConstructor
    public static final class PreviewInput {
        private Meta meta;
        private Constraint constraint;
        private Spec spec;
        private String html;
        private byte[] screenshot;
    }
}
