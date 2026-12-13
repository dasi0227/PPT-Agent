package com.dasi.ppt.agent.domain.agent.service.tool.impl;

import com.dasi.ppt.agent.domain.agent.service.tool.Tool;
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

    @Getter
    @SuperBuilder
    @AllArgsConstructor
    @NoArgsConstructor
    public static class Request extends Tool.ToolRequest {
        private String slideId;
        private Boolean needAssess;
    }

    @Getter
    @SuperBuilder
    @AllArgsConstructor
    @NoArgsConstructor
    public static class Response extends Tool.ToolResponse {
        private byte[] screenshot;
        private String screenshotId;
        private List<String> diagnostics;
        private Preview preview;

        @Getter
        @Builder
        @AllArgsConstructor
        @NoArgsConstructor
        public static class Preview {
            private double contentCoverage;
            private double expressionClarity;
            private double requirementAdherence;
        }
    }

    @Override
    public Response execute(Request request {
        throw new UnsupportedOperationException();
    }
}
