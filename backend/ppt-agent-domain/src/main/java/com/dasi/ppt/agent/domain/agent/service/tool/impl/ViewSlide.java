package com.dasi.ppt.agent.domain.agent.service.tool.impl;

import com.dasi.ppt.agent.domain.agent.repository.IAgentRepository;
import com.dasi.ppt.agent.domain.agent.service.tool.Tool;
import com.dasi.ppt.agent.domain.agent.service.tool.enumeration.ToolError;
import com.dasi.ppt.agent.domain.agent.service.tool.enumeration.ToolStatus;
import com.dasi.ppt.agent.domain.shared.gateway.IFileGateway;
import com.dasi.ppt.agent.domain.shared.service.PathService;
import com.fasterxml.jackson.annotation.JsonIgnore;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.RequiredArgsConstructor;
import lombok.experimental.SuperBuilder;
import org.springframework.stereotype.Component;

import java.nio.file.Path;

@Component("view_slide")
@RequiredArgsConstructor
public class ViewSlide implements Tool<ViewSlide.Request> {

    private final IAgentRepository agentRepository;
    private final PathService pathService;
    private final IFileGateway fileGateway;

    @Getter
    @SuperBuilder
    @AllArgsConstructor
    @NoArgsConstructor
    public static class Request extends Tool.ToolRequest {
        private String slideId;
        private String screenshotId;
    }

    @Getter
    @SuperBuilder
    @AllArgsConstructor
    @NoArgsConstructor
    public static class Response extends Tool.ToolResponse {
        @JsonIgnore
        private byte[] screenshot;
        private String screenshotId;
    }

    @Override
    public Response execute(Request request) {
        // 1. 确定要读取的截图，按页面查看时查询最新截图 ID
        String projectId = request.getToolContext().getProjectId();
        String screenshotId = request.getScreenshotId();
        if (screenshotId == null) {
            String slideId = request.getSlideId();
            screenshotId = agentRepository.findLatestScreenshotId(projectId, slideId);
            if (screenshotId == null) {
                return Response.builder()
                        .toolStatus(ToolStatus.FAILED)
                        .toolError(ToolError.NOT_FOUND)
                        .reason("页面尚无已保存的渲染截图：" + slideId)
                        .correction("请核对大纲中的 slide_id，或先调用 render_slide 渲染该页面后再查看截图。")
                        .build();
            }
        }

        // 2. 读取截图文件
        Path screenshotPath = pathService.screenshot(projectId, screenshotId);
        byte[] screenshot = fileGateway.readFile(screenshotPath);
        if (screenshot == null) {
            return Response.builder()
                    .toolStatus(ToolStatus.FAILED)
                    .toolError(ToolError.NOT_FOUND)
                    .reason("页面渲染截图文件不存在：" + screenshotId)
                    .correction("请核对当前项目中 render_slide 返回的 screenshot_id。如需新截图，请重新渲染页面。")
                    .build();
        }

        // 3. 返回截图 ID 与截图字节
        return Response.builder()
                .toolStatus(ToolStatus.COMPLETED)
                .screenshot(screenshot)
                .screenshotId(screenshotId)
                .build();
    }
}
