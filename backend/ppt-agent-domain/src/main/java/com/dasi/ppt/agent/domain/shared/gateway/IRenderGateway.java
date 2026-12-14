package com.dasi.ppt.agent.domain.shared.gateway;

import com.dasi.ppt.agent.domain.shared.entity.Appearance;
import com.dasi.ppt.agent.domain.shared.enumeration.ExportFormat;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.io.InputStream;
import java.util.List;

public interface IRenderGateway {

    RenderResult render(RenderRequest renderRequest);

    byte[] compress(byte[] screenshot);

    ExportResult export(ExportRequest exportRequest);

    @Builder
    @Getter
    @AllArgsConstructor
    @NoArgsConstructor
    class RenderRequest {
        private String slideId;
        private String html;
        private Appearance appearance;
        private String chapterTitle;
        private int pageNumber;
        private int totalPages;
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
        private Appearance appearance;
        private List<ExportSlide> slides;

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
