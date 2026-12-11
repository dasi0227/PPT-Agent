package com.dasi.ppt.agent.domain.shared.gateway;

import com.dasi.ppt.agent.domain.project.model.enumeration.DecorationPosition;
import com.dasi.ppt.agent.domain.project.model.enumeration.DecorationType;
import com.dasi.ppt.agent.domain.project.model.enumeration.ExportFormat;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.io.InputStream;
import java.util.List;
import java.util.Map;

public interface IRenderGateway {

    RenderResult render(RenderRequest renderRequest);

    ExportResult export(ExportRequest exportRequest);

    @Builder
    @Getter
    @AllArgsConstructor
    @NoArgsConstructor
    class RenderRequest {
        private String slideId;
        private String html;
        private String themeCss;
        private Map<DecorationType, DecorationPosition> positions;
        private String deckTitle;
        private String chapterTitle;
        private int pageNumber;
        private int totalPages;
        private byte[] logo;
    }

    @Builder
    @Getter
    @AllArgsConstructor
    @NoArgsConstructor
    class RenderResult {
        private byte[] screenshot;
        private List<String> layoutIssues;
    }

    @Builder
    @Getter
    @AllArgsConstructor
    @NoArgsConstructor
    class ExportRequest {
        private ExportFormat format;
        private String projectName;
        private String deckTitle;
        private List<ExportSlide> slides;
        private String themeCss;
        private Map<DecorationType, DecorationPosition> positions;
        private byte[] logo;

        @Builder
        @Getter
        @AllArgsConstructor
        @NoArgsConstructor
        public static class ExportSlide {
            private String slideId;
            private String title;
            private String html;
            private String chapterTitle;
        }
    }

    @Data
    @Builder
    @AllArgsConstructor
    @NoArgsConstructor
    class ExportResult {
        private String filename;
        private long size;
        private InputStream content;
    }
}
