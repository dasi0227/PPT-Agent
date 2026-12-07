package com.dasi.ppt.agent.domain.agent.service.tool.impl;

import com.dasi.ppt.agent.domain.agent.service.tool.Tool;
import com.dasi.ppt.agent.domain.agent.service.tool.enumeration.ToolStatus;
import com.dasi.ppt.agent.domain.project.model.entity.Outline;
import com.dasi.ppt.agent.domain.project.model.enumeration.DeckFileType;
import com.dasi.ppt.agent.domain.shared.exception.ErrorCode;
import com.dasi.ppt.agent.domain.shared.gateway.IFileGateway;
import com.dasi.ppt.agent.domain.shared.service.LockService;
import com.dasi.ppt.agent.domain.shared.service.PathService;
import com.dasi.ppt.agent.domain.shared.service.SchemaService;
import com.dasi.ppt.agent.domain.shared.util.HashUtil;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.RequiredArgsConstructor;
import lombok.experimental.SuperBuilder;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.nio.file.Path;

import static com.dasi.ppt.agent.domain.shared.exception.BusinessException.notFound;

@Component("read_resource")
@RequiredArgsConstructor
public class ReadResourceTool implements Tool<ReadResourceTool.Request> {

    private final IFileGateway fileGateway;
    private final PathService pathService;
    private final LockService lockService;
    private final SchemaService schemaService;

    @Override
    public Response execute(Request request) {
        String projectId = request.getToolContext().getProjectId();
        String slideId = request.getSlideId();
        synchronized (lockService.projectLock(projectId)) {
            if (slideId != null) {
                byte[] outlineBytes = fileGateway.readFile(pathService.outline(projectId));
                Outline outline = schemaService.decode(DeckFileType.OUTLINE, outlineBytes, Outline.class);
                if (outline == null || !outline.slideIds().contains(slideId)) {
                    throw notFound(ErrorCode.FILE_NOT_FOUND, "页面不在当前大纲中");
                }
            }
            Path resourcePath = pathService.document(projectId, request.getDeckFileType(), slideId);
            byte[] resourceBytes = fileGateway.readFile(resourcePath);
            if (resourceBytes == null) throw notFound(ErrorCode.FILE_NOT_FOUND);
            request.getToolContext().getRunState().getReadBaselines().put(resourcePath.getFileName().toString(), HashUtil.contentHash(resourceBytes));
            return Response.builder()
                    .toolStatus(ToolStatus.COMPLETED)
                    .content(new String(resourceBytes, StandardCharsets.UTF_8))
                    .build();
        }
    }

    @Getter
    @SuperBuilder
    @NoArgsConstructor(access = AccessLevel.PRIVATE)
    public static class Request extends Tool.ToolRequest {

        @JsonProperty("type")
        private DeckFileType deckFileType;
        @JsonProperty("slide_id")
        private String slideId;
    }

    @Getter
    @SuperBuilder
    public static class Response extends Tool.ToolResponse {

        private final String content;
    }
}
