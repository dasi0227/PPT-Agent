package com.dasi.ppt.agent.domain.agent.service.tool.impl.readimage;

import com.dasi.ppt.agent.domain.agent.service.tool.enumeration.ToolStatus;
import com.dasi.ppt.agent.domain.agent.repository.IAgentRepository;
import com.dasi.ppt.agent.domain.agent.service.tool.Tool;
import com.dasi.ppt.agent.domain.shared.exception.ErrorCode;
import com.dasi.ppt.agent.domain.shared.gateway.IFileGateway;
import com.dasi.ppt.agent.domain.shared.service.PathService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.nio.file.Path;

import static com.dasi.ppt.agent.domain.shared.exception.BusinessException.illegal;
import static com.dasi.ppt.agent.domain.shared.exception.BusinessException.notFound;

@Component("read_image")
@RequiredArgsConstructor
public class ReadImageTool implements Tool<ReadImageRequest> {

    private final IAgentRepository agentRepository;
    private final PathService pathService;
    private final IFileGateway fileGateway;

    @Override
    public ReadImageResponse execute(ReadImageRequest readImageRequest) {
        String projectId = readImageRequest.getToolContext().getProjectId();
        String slideId = readImageRequest.getSlideId();
        String imageId = readImageRequest.getAttachmentId();
        if (slideId != null) {
            imageId = agentRepository.findLatestScreenshotId(projectId, slideId);
            if (imageId == null) throw notFound(ErrorCode.FILE_NOT_FOUND, "该页面尚无已保存的截图");
        }
        ReadImageResponse.Reference reference = ReadImageResponse.Reference.builder()
                .source(slideId == null ? "attachment" : "render")
                .id(imageId)
                .slideId(slideId)
                .build();
        byte[] imageBytes = readImage(projectId, reference);
        if (imageBytes == null) throw notFound(ErrorCode.FILE_NOT_FOUND);
        return ReadImageResponse.builder()
                .toolStatus(ToolStatus.COMPLETED)
                .reference(reference)
                .image(imageBytes)
                .build();
    }

    public byte[] readImage(String projectId, ReadImageResponse.Reference reference) {
        if (!reference.id().matches("[a-f0-9]{32}")) throw illegal("图片标识无效");
        Path imagePath = switch (reference.source()) {
            case "attachment" -> pathService.attachment(projectId, reference.id());
            case "render" -> pathService.screenshot(projectId, reference.id());
            default -> throw illegal("图片来源无效");
        };
        return fileGateway.readFile(imagePath);
    }
}
