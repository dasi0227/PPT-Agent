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

    /** 渲染单页幻灯片并检测版面问题。 */
    RenderResult render(RenderRequest renderRequest);

    /** 将单页 PNG 截图压缩为 512 × 288 的 WebP 缩略图。 */
    byte[] compress(byte[] screenshot);

    /** 导出整份演示文稿。 */
    ExportResult export(ExportRequest exportRequest);

    @Builder
    @Getter
    @AllArgsConstructor
    @NoArgsConstructor
    class RenderRequest {
        private String slideId;
        private String html;
        private String deckTitle;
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
        private String deckTitle;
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
