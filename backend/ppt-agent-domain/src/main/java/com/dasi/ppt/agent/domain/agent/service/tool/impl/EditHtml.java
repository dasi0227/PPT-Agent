package com.dasi.ppt.agent.domain.agent.service.tool.impl;

import com.dasi.ppt.agent.domain.agent.service.change.ChangeService;
import com.dasi.ppt.agent.domain.agent.service.run.entity.RunInfo;
import com.dasi.ppt.agent.domain.agent.service.run.entity.RunState;
import com.dasi.ppt.agent.domain.agent.service.tool.Tool;
import com.dasi.ppt.agent.domain.agent.service.tool.enumeration.ToolError;
import com.dasi.ppt.agent.domain.agent.service.tool.enumeration.ToolStatus;
import com.dasi.ppt.agent.domain.agent.service.change.entity.Change;
import com.dasi.ppt.agent.domain.project.service.ProjectService;
import com.dasi.ppt.agent.domain.shared.entity.Document;
import com.dasi.ppt.agent.domain.shared.enumeration.BaselineState;
import com.dasi.ppt.agent.domain.shared.enumeration.ErrorCode;
import com.dasi.ppt.agent.domain.shared.enumeration.FileType;
import com.dasi.ppt.agent.domain.shared.exception.BusinessException;
import com.dasi.ppt.agent.domain.shared.service.DeckService;
import com.dasi.ppt.agent.domain.shared.service.PathService;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.RequiredArgsConstructor;
import lombok.experimental.SuperBuilder;
import org.springframework.stereotype.Component;

import java.util.List;

@Component("edit_html")
@RequiredArgsConstructor
public class EditHtml implements Tool<EditHtml.Request> {

    private final ProjectService projectService;
    private final DeckService deckService;
    private final ChangeService changeService;

    @Getter
    @SuperBuilder
    @AllArgsConstructor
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
    @AllArgsConstructor
    @NoArgsConstructor
    public static class Response extends Tool.ToolResponse {
        private Change change;
    }

    @Override
    public Response execute(Request request) {
        // 1. 解析上下文并校验当前页面是否在 Run 授权范围内
        String projectId = request.getToolContext().getProjectId();
        String slideId = request.getSlideId();
        RunState runState = request.getToolContext().getRunState();
        RunInfo runInfo = runState.getRunInfo();
        if (!runState.getRunScope().getSlideIds().contains(slideId)) {
            return Response.builder()
                    .toolStatus(ToolStatus.FAILED)
                    .toolError(ToolError.OUT_OF_SCOPE)
                    .reason("当前授权范围不包含目标页面：" + slideId)
                    .correction("请先调用 request_privilege 申请修改该页面的权限，或仅修改已授权范围内的页面。")
                    .build();
        }

        // 2. 读取当前页面 HTML 文件并校验已有文件的已读基准
        String fileName = PathService.documentName(FileType.HTML, slideId);
        Document<String> before = deckService.readHtml(projectId, slideId);
        String currentHash = before.getHash();
        BaselineState baselineState = BaselineState.resolve(currentHash, runState.getReadBaselines().get(fileName));
        if (baselineState == BaselineState.UNTRACKED) {
            return Response.builder()
                    .toolStatus(ToolStatus.FAILED)
                    .toolError(ToolError.TOOL_EXECUTE_FAIL)
                    .reason("修改已有页面 HTML 前尚未读取当前文件内容：" + fileName)
                    .correction("请先调用 read_deck 读取该页面的 html 获取当前内容，再调用 edit_html 修改。")
                    .build();
        }
        if (baselineState == BaselineState.STALE) {
            return Response.builder()
                    .toolStatus(ToolStatus.FAILED)
                    .toolError(ToolError.TOOL_EXECUTE_FAIL)
                    .reason("页面 HTML 自上次读取后已发生变化：" + fileName)
                    .correction("请先调用 read_deck 重新读取该页面的最新 html 后，再调用 edit_html 提交修改。")
                    .build();
        }
        if (baselineState == BaselineState.MISSING && request.getEdits() != null) {
            return Response.builder()
                    .toolStatus(ToolStatus.FAILED)
                    .toolError(ToolError.NOT_FOUND)
                    .reason("页面 HTML 文件尚未创建，无法执行局部替换：" + fileName)
                    .correction("请使用 content 参数传入完整 HTML 文档以创建该页面。")
                    .build();
        }

        // 3. 生成目标 HTML（全量覆盖或按顺序执行精确唯一替换）
        String html;
        if (request.getContent() != null) {
            html = request.getContent();
        } else {
            html = before.getValue();
            List<Request.Edit> edits = request.getEdits();
            for (int index = 0; index < edits.size(); index++) {
                Request.Edit edit = edits.get(index);
                String oldText = edit.getOldText();
                String newText = edit.getNewText();
                // 3.1 校验原文存在且唯一匹配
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
                // 3.2 字面量替换该处文本
                html = html.substring(0, firstIndex) + newText + html.substring(firstIndex + oldText.length());
            }
        }

        // 4. 在项目锁内复核基准、校验结构与大纲并提交
        Document<String> after;
        try {
            after = projectService.saveHtml(projectId, slideId, currentHash, html, runInfo.getId());
        } catch (BusinessException ex) {
            if (ex.getErrorCode() == ErrorCode.SLIDE_NOT_FOUND) {
                return Response.builder()
                        .toolStatus(ToolStatus.FAILED)
                        .toolError(ToolError.NOT_FOUND)
                        .reason(ex.getMessage() + "：" + slideId)
                        .correction("请核对当前 outline 中的 slide_id，或先调用 edit_outline 创建该页面后再编写 HTML。")
                        .build();
            }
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

        // 5. 记录本次编辑和净变更并返回完成状态
        Change change = changeService.recordChange(runState, FileType.HTML, slideId, before, after);
        return Response.builder()
                .toolStatus(ToolStatus.COMPLETED)
                .change(change)
                .build();
    }
}
