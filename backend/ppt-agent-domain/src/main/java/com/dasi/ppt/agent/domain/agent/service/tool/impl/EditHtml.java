package com.dasi.ppt.agent.domain.agent.service.tool.impl;

import com.dasi.ppt.agent.domain.agent.model.entity.Run;
import com.dasi.ppt.agent.domain.agent.model.entity.RunScope;
import com.dasi.ppt.agent.domain.agent.service.run.RunState;
import com.dasi.ppt.agent.domain.agent.service.run.enumeration.RunStatus;
import com.dasi.ppt.agent.domain.agent.service.tool.Tool;
import com.dasi.ppt.agent.domain.agent.service.tool.enumeration.ToolError;
import com.dasi.ppt.agent.domain.agent.service.tool.enumeration.ToolStatus;
import com.dasi.ppt.agent.domain.project.model.entity.Outline;
import com.dasi.ppt.agent.domain.project.model.enumeration.FileType;
import com.dasi.ppt.agent.domain.project.service.DeckService;
import com.dasi.ppt.agent.domain.shared.exception.BusinessException;
import com.dasi.ppt.agent.domain.shared.exception.ErrorCode;
import com.dasi.ppt.agent.domain.shared.gateway.IFileGateway;
import com.dasi.ppt.agent.domain.shared.service.PathService;
import com.dasi.ppt.agent.domain.shared.service.SchemaService;
import com.dasi.ppt.agent.domain.shared.util.HashUtil;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.RequiredArgsConstructor;
import lombok.experimental.SuperBuilder;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.CancellationException;

@Component("edit_html")
@RequiredArgsConstructor
public class EditHtml implements Tool<EditHtml.Request> {

    private final IFileGateway fileGateway;
    private final PathService pathService;
    private final SchemaService schemaService;
    private final DeckService deckService;

    @Getter
    @SuperBuilder
    @NoArgsConstructor
    public static class Request extends Tool.ToolRequest {
        private String slideId;
        private String content;
        private List<Edit> edits;

        @Getter
        @Builder
        @AllArgsConstructor
        @NoArgsConstructor
        public static class Edit {
            private String oldText;
            private String newText;
        }
    }

    @Getter
    @SuperBuilder
    @NoArgsConstructor
    public static class Response extends Tool.ToolResponse {
    }

    @Override
    public Response execute(Request request) {
        // 1. 解析上下文并校验当前页面是否在 Run 授权范围内
        String projectId = request.getToolContext().getProjectId();
        String slideId = request.getSlideId();
        RunState runState = request.getToolContext().getRunState();
        Run run = runState.getRun();
        RunScope runScope = run.getRunScope();
        if (runScope != null && runScope.getSlideIds() != null && !runScope.getSlideIds().contains(slideId)) {
            return Response.builder()
                    .toolStatus(ToolStatus.FAILED)
                    .toolError(ToolError.OUT_OF_SCOPE)
                    .reason("当前授权范围不包含目标页面：" + slideId)
                    .correction("请先调用 request_privilege 申请修改该页面的权限，或仅修改已授权范围内的页面。")
                    .build();
        }

        // 2. 校验目标页面存在于当前大纲中
        byte[] outlineBytes = fileGateway.readFile(pathService.outline(projectId));
        Outline currentOutline = schemaService.decode(FileType.OUTLINE, outlineBytes, Outline.class);
        if (currentOutline == null || !currentOutline.slideIds().contains(slideId)) {
            return Response.builder()
                    .toolStatus(ToolStatus.FAILED)
                    .toolError(ToolError.NOT_FOUND)
                    .reason("幻灯片不在当前大纲中：" + slideId)
                    .correction("请核对当前 outline 中的 slide_id，或先调用 edit_outline 创建该页面后再编写 HTML。")
                    .build();
        }

        // 3. 读取当前页面 HTML 文件并校验已有文件的已读基准
        Path filePath = pathService.slideHtml(projectId, slideId);
        String fileName = filePath.getFileName().toString();
        byte[] currentBytes = fileGateway.readFile(filePath);
        String currentHash = HashUtil.contentHash(currentBytes);
        if (currentBytes != null) {
            String baselineHash = runState.getReadBaselines().get(fileName);
            if (baselineHash == null) {
                return Response.builder()
                        .toolStatus(ToolStatus.FAILED)
                        .toolError(ToolError.TOOL_EXECUTE_FAIL)
                        .reason("修改已有页面 HTML 前尚未读取当前文件内容：" + fileName)
                        .correction("请先调用 read_deck 读取该页面的 html 获取当前内容，再调用 edit_html 修改。")
                        .build();
            }
            if (!baselineHash.equals(currentHash)) {
                return Response.builder()
                        .toolStatus(ToolStatus.FAILED)
                        .toolError(ToolError.TOOL_EXECUTE_FAIL)
                        .reason("页面 HTML 自上次读取后已发生变化：" + fileName)
                        .correction("请先调用 read_deck 重新读取该页面的最新 html 后，再调用 edit_html 提交修改。")
                        .build();
            }
        } else if (request.getEdits() != null) {
            return Response.builder()
                    .toolStatus(ToolStatus.FAILED)
                    .toolError(ToolError.NOT_FOUND)
                    .reason("页面 HTML 文件尚未创建，无法执行局部替换：" + fileName)
                    .correction("请使用 content 参数传入完整 HTML 文档以创建该页面。")
                    .build();
        }

        // 4. 生成目标 HTML（全量覆盖或按顺序执行精确唯一替换）
        String html;
        if (request.getContent() != null) {
            html = request.getContent();
        } else {
            html = new String(currentBytes, StandardCharsets.UTF_8);
            List<Request.Edit> edits = request.getEdits();
            for (int index = 0; index < edits.size(); index++) {
                Request.Edit edit = edits.get(index);
                String oldText = edit.getOldText();
                String newText = edit.getNewText();
                // 4.1 校验原文存在且唯一匹配
                int firstIndex = html.indexOf(oldText);
                if (firstIndex < 0) {
                    return Response.builder()
                            .toolStatus(ToolStatus.FAILED)
                            .toolError(ToolError.NOT_FOUND)
                            .reason("第 " + (index + 1) + " 条替换未找到匹配原文：" + fileName)
                            .correction("请调用 read_deck 核对最新 html 源码与空白字符，确保 old_text 精确匹配后重试。")
                            .build();
                }
                if (html.indexOf(oldText, firstIndex + 1) >= 0) {
                    return Response.builder()
                            .toolStatus(ToolStatus.FAILED)
                            .toolError(ToolError.TOOL_ARGUMENT_INVALID)
                            .reason("第 " + (index + 1) + " 条替换命中多处文本，无法唯一替换：" + fileName)
                            .correction("请为该条替换补充更多上下文字符，使 old_text 在源码中仅匹配一次后重试。")
                            .build();
                }
                // 4.2 字面量替换该处文本
                html = html.substring(0, firstIndex) + newText + html.substring(firstIndex + oldText.length());
            }
        }

        // 5. 写入前复核取消状态
        if (run.getRunStatus() == RunStatus.CANCELLING || run.getRunStatus() == RunStatus.CANCELLED) {
            throw new CancellationException();
        }

        // 6. 由 DeckService 在项目写锁内复核基准、校验结构与大纲并提交
        String contentHash;
        try {
            contentHash = deckService.saveSlideHtml(projectId, slideId, currentHash, html, run.getId());
        } catch (BusinessException ex) {
            if (ex.getErrorCode() == ErrorCode.CONTENT_CONFLICT) {
                return Response.builder()
                        .toolStatus(ToolStatus.FAILED)
                        .toolError(ToolError.TOOL_EXECUTE_FAIL)
                        .reason(ex.getMessage())
                        .correction("文件在提交前已被其他操作修改，请先调用 read_deck 重新读取最新 html 后重试。")
                        .build();
            }
            if (ex.getErrorCode() == ErrorCode.INVALID_ARGUMENT) {
                return Response.builder()
                        .toolStatus(ToolStatus.FAILED)
                        .toolError(ToolError.TOOL_ARGUMENT_INVALID)
                        .reason(ex.getMessage())
                        .correction("请根据校验错误修正 HTML 结构或核对大纲后重试。")
                        .build();
            }
            throw ex;
        }

        // 7. 更新已读基准并返回完成状态
        runState.getReadBaselines().put(fileName, contentHash);
        return Response.builder()
                .toolStatus(ToolStatus.COMPLETED)
                .build();
    }
}
