package com.dasi.ppt.agent.domain.agent.service.tool.impl;

import com.dasi.ppt.agent.domain.agent.service.run.entity.RunState;
import com.dasi.ppt.agent.domain.agent.service.tool.Tool;
import com.dasi.ppt.agent.domain.agent.service.tool.enumeration.ToolError;
import com.dasi.ppt.agent.domain.agent.service.tool.enumeration.ToolStatus;
import com.dasi.ppt.agent.domain.shared.entity.Document;
import com.dasi.ppt.agent.domain.shared.enumeration.FileType;
import com.dasi.ppt.agent.domain.shared.service.DeckService;
import com.dasi.ppt.agent.domain.shared.service.PathService;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.RequiredArgsConstructor;
import lombok.experimental.SuperBuilder;
import org.springframework.stereotype.Component;

import java.nio.file.Path;

@Component("read_deck")
@RequiredArgsConstructor
public class ReadDeck implements Tool<ReadDeck.Request> {

    private final DeckService deckService;
    private final PathService pathService;

    @Getter
    @SuperBuilder
    @AllArgsConstructor
    @NoArgsConstructor
    public static class Request extends Tool.ToolRequest {
        private FileType fileType;
        private String slideId;
    }

    @Getter
    @SuperBuilder
    @AllArgsConstructor
    @NoArgsConstructor
    public static class Response extends Tool.ToolResponse {
        private String content;
    }

    @Override
    public Response execute(Request request) {
        // 1. 解析文件路径
        String projectId = request.getToolContext().getProjectId();
        String slideId = request.getSlideId();
        FileType fileType = request.getFileType();
        Path filePath = pathService.document(projectId, fileType, slideId);
        String fileName = filePath.getFileName().toString();

        // 2. 读取文件内容
        Document<?> document = switch (fileType) {
            case META -> deckService.readMeta(projectId);
            case CONSTRAINT -> deckService.readConstraint(projectId);
            case OUTLINE -> deckService.readOutline(projectId);
            case SPEC -> deckService.readSpec(projectId, slideId);
            case HTML -> deckService.readHtml(projectId, slideId);
        };
        if (document.getSource() == null) {
            return Response.builder()
                    .toolStatus(ToolStatus.FAILED)
                    .toolError(ToolError.NOT_FOUND)
                    .reason("文稿文件不存在：" + fileName)
                    .correction("请核对 project_state 中的文件状态和大纲中的 slide_id；若该文件尚未创建，可直接调用对应的 edit_* 工具创建。")
                    .build();
        }

        // 3. 记录内容基准
        RunState runState = request.getToolContext().getRunState();
        runState.getReadBaselines().put(fileName, document.getHash());

        // 4. 返回完整字符串内容
        return Response.builder()
                .toolStatus(ToolStatus.COMPLETED)
                .content(document.getSource())
                .build();
    }
}
