package com.dasi.ppt.agent.domain.agent.service.tool.impl;

import com.dasi.ppt.agent.domain.agent.repository.IAgentRepository;
import com.dasi.ppt.agent.domain.agent.service.tool.Tool;
import com.dasi.ppt.agent.domain.agent.service.tool.enumeration.ToolStatus;
import com.dasi.ppt.agent.domain.shared.exception.ErrorCode;
import com.dasi.ppt.agent.domain.shared.gateway.IFileGateway;
import com.dasi.ppt.agent.domain.shared.service.PathService;
import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.RequiredArgsConstructor;
import lombok.experimental.SuperBuilder;
import org.springframework.stereotype.Component;

import java.nio.file.Path;

import static com.dasi.ppt.agent.domain.shared.exception.BusinessException.illegal;
import static com.dasi.ppt.agent.domain.shared.exception.BusinessException.notFound;

@Component("view_image")
@RequiredArgsConstructor
public class ViewImageTool implements Tool<ViewImageTool.Request> {

    private final IAgentRepository agentRepository;
    private final PathService pathService;
    private final IFileGateway fileGateway;

    @Override
    public Response execute(Request request) {
        String projectId = request.getToolContext().getProjectId();
        String slideId = request.getSlideId();
        String imageId = request.getAttachmentId();
        if (slideId != null) {
            imageId = agentRepository.findLatestScreenshotId(projectId, slideId);
            if (imageId == null) throw notFound(ErrorCode.FILE_NOT_FOUND, "该页面尚无已保存的截图");
        }
        Response.Reference reference = Response.Reference.builder()
                .source(slideId == null ? "attachment" : "render")
                .id(imageId)
                .slideId(slideId)
                .build();
        byte[] imageBytes = loadImageBytes(projectId, reference);
        if (imageBytes == null) throw notFound(ErrorCode.FILE_NOT_FOUND);
        return Response.builder()
                .toolStatus(ToolStatus.COMPLETED)
                .reference(reference)
                .image(imageBytes)
                .build();
    }

    public byte[] loadImageBytes(String projectId, Response.Reference reference) {
        if (!reference.id().matches("[a-f0-9]{32}")) throw illegal("图片标识无效");
        Path imagePath = switch (reference.source()) {
            case "attachment" -> pathService.attachment(projectId, reference.id());
            case "render" -> pathService.screenshot(projectId, reference.id());
            default -> throw illegal("图片来源无效");
        };
        return fileGateway.readFile(imagePath);
    }

    @Getter
    @SuperBuilder
    @NoArgsConstructor(access = AccessLevel.PRIVATE)
    public static class Request extends Tool.ToolRequest {

        @JsonProperty("attachment_id")
        private String attachmentId;
        @JsonProperty("slide_id")
        private String slideId;
    }

    @Getter
    @SuperBuilder
    public static class Response extends Tool.ToolResponse {

        @JsonIgnore
        private final byte[] image;

        @JsonProperty("image")
        private final Reference reference;

        @Builder
        public record Reference(String source, String id, @JsonProperty("slide_id") String slideId) {}
    }
}
