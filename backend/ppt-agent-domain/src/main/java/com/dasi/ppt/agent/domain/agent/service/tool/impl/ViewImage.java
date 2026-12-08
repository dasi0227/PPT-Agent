package com.dasi.ppt.agent.domain.agent.service.tool.impl;

import com.dasi.ppt.agent.domain.agent.repository.IAgentRepository;
import com.dasi.ppt.agent.domain.agent.service.tool.Tool;
import com.dasi.ppt.agent.domain.agent.service.tool.enumeration.ToolError;
import com.dasi.ppt.agent.domain.agent.service.tool.enumeration.ToolStatus;
import com.dasi.ppt.agent.domain.shared.gateway.IFileGateway;
import com.dasi.ppt.agent.domain.shared.service.PathService;
import com.fasterxml.jackson.annotation.JsonIgnore;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.RequiredArgsConstructor;
import lombok.experimental.SuperBuilder;
import org.springframework.stereotype.Component;

import java.nio.file.Path;

@Component("view_image")
@RequiredArgsConstructor
public class ViewImage implements Tool<ViewImage.Request> {

    private final IAgentRepository agentRepository;
    private final PathService pathService;
    private final IFileGateway fileGateway;

    @Override
    public Response execute(Request request) {
        // 1. 查询页面最新截图 ID
        String projectId = request.getToolContext().getProjectId();
        String slideId = request.getSlideId();
        String screenshotId = agentRepository.findLatestScreenshotId(projectId, slideId);
        if (screenshotId == null) {
            return Response.builder()
                    .toolStatus(ToolStatus.FAILED)
                    .toolError(ToolError.NOT_FOUND)
                    .reason("页面尚无已保存的渲染截图：" + slideId)
                    .correction("请核对大纲中的 slide_id，或先调用 render_slide 渲染该页面后再查看截图。")
                    .build();
        }

        // 2. 读取截图文件
        Path screenshotPath = pathService.screenshot(projectId, screenshotId);
        byte[] imageBytes = fileGateway.readFile(screenshotPath);
        if (imageBytes == null) {
            return Response.builder()
                    .toolStatus(ToolStatus.FAILED)
                    .toolError(ToolError.NOT_FOUND)
                    .reason("页面渲染截图文件不存在：" + screenshotId)
                    .correction("请重新调用 render_slide 生成该页面的最新截图。")
                    .build();
        }

        // 3. 返回截图 ID 与图片字节
        return Response.builder()
                .toolStatus(ToolStatus.COMPLETED)
                .image(imageBytes)
                .screenshotId(screenshotId)
                .build();
    }

    @Getter
    @SuperBuilder
    @NoArgsConstructor
    public static class Request extends Tool.ToolRequest {
        private String slideId;
    }

    @Getter
    @SuperBuilder
    @NoArgsConstructor
    public static class Response extends Tool.ToolResponse {
        @JsonIgnore
        private byte[] image;
        private String screenshotId;
    }
}
