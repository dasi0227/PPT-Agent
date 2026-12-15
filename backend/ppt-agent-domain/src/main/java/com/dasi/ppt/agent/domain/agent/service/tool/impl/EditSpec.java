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
import com.dasi.ppt.agent.domain.shared.entity.Spec;
import com.dasi.ppt.agent.domain.shared.enumeration.BaselineState;
import com.dasi.ppt.agent.domain.shared.enumeration.ErrorCode;
import com.dasi.ppt.agent.domain.shared.enumeration.FileType;
import com.dasi.ppt.agent.domain.shared.enumeration.SlidePurpose;
import com.dasi.ppt.agent.domain.shared.exception.BusinessException;
import com.dasi.ppt.agent.domain.shared.service.DeckService;
import com.dasi.ppt.agent.domain.shared.service.PathService;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.RequiredArgsConstructor;
import lombok.experimental.SuperBuilder;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Objects;

@Component("edit_spec")
@RequiredArgsConstructor
public class EditSpec implements Tool<EditSpec.Request> {

    private final ProjectService projectService;
    private final DeckService deckService;
    private final ChangeService changeService;

    @Getter
    @SuperBuilder
    @AllArgsConstructor
    @NoArgsConstructor
    public static class Request extends Tool.ToolRequest {
        private String slideId;
        private String core;
        private String layout;
        private SlidePurpose purpose;
        private List<Spec.Element> elements;
    }

    @Getter
    @SuperBuilder
    @AllArgsConstructor
    @NoArgsConstructor
    public static class Response extends Tool.ToolResponse {
        private Spec content;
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

        // 2. 读取当前页面规格文件并校验已有文件的已读基准
        String fileName = PathService.documentName(FileType.SPEC, slideId);
        Document<Spec> before = deckService.readSpec(projectId, slideId);
        String currentHash = before.getHash();
        BaselineState baselineState = BaselineState.resolve(currentHash, runState.getReadBaselines().get(fileName));
        if (baselineState == BaselineState.UNTRACKED) {
            return Response.builder()
                    .toolStatus(ToolStatus.FAILED)
                    .toolError(ToolError.TOOL_EXECUTE_FAIL)
                    .reason("修改已有页面规格前尚未读取当前文件内容：" + fileName)
                    .correction("请先调用 read_deck 读取该页面的 spec 获取当前内容，再调用 edit_spec 修改。")
                    .build();
        }
        if (baselineState == BaselineState.STALE) {
            return Response.builder()
                    .toolStatus(ToolStatus.FAILED)
                    .toolError(ToolError.TOOL_EXECUTE_FAIL)
                    .reason("页面规格自上次读取后已发生变化：" + fileName)
                    .correction("请先调用 read_deck 重新读取该页面的最新 spec 后，再调用 edit_spec 提交修改。")
                    .build();
        }

        // 3. 按字段合并生成目标规格
        Spec current = before.getValue();
        Spec spec;
        if (current == null) {
            if (request.getCore() == null || request.getPurpose() == null || request.getLayout() == null) {
                return Response.builder()
                        .toolStatus(ToolStatus.FAILED)
                        .toolError(ToolError.TOOL_ARGUMENT_INVALID)
                        .reason("新建页面规格必须提供 core、purpose 和 layout：" + slideId)
                        .correction("请补充缺失的 core、purpose 或 layout 字段后重试。")
                        .build();
            }
            spec = Spec.builder()
                    .core(request.getCore())
                    .purpose(request.getPurpose())
                    .layout(request.getLayout())
                    .elements(Objects.requireNonNullElse(request.getElements(), List.of()))
                    .build();
        } else {
            spec = Spec.builder()
                    .core(Objects.requireNonNullElse(request.getCore(), current.getCore()))
                    .purpose(Objects.requireNonNullElse(request.getPurpose(), current.getPurpose()))
                    .layout(Objects.requireNonNullElse(request.getLayout(), current.getLayout()))
                    .elements(Objects.requireNonNullElse(request.getElements(), current.getElements()))
                    .build();
        }

        // 4. 在项目锁内复核基准、校验格式与大纲并提交
        Document<Spec> after;
        try {
            after = projectService.saveSpec(projectId, slideId, currentHash, spec, runInfo.getId());
        } catch (BusinessException ex) {
            if (ex.getErrorCode() == ErrorCode.SLIDE_NOT_FOUND) {
                return Response.builder()
                        .toolStatus(ToolStatus.FAILED)
                        .toolError(ToolError.NOT_FOUND)
                        .reason(ex.getMessage() + "：" + slideId)
                        .correction("请核对当前 outline 中的 slide_id，或先调用 edit_outline 创建该页面后再编写规格。")
                        .build();
            }
            if (ex.getErrorCode() == ErrorCode.CONTENT_CONFLICT) {
                return Response.builder()
                        .toolStatus(ToolStatus.FAILED)
                        .toolError(ToolError.TOOL_EXECUTE_FAIL)
                        .reason(ex.getMessage())
                        .correction("文件在提交前已被其他操作修改，请先调用 read_deck 重新读取最新 spec 后重试。")
                        .build();
            }
            if (ex.getErrorCode() == ErrorCode.INVALID_ARGUMENT) {
                return Response.builder()
                        .toolStatus(ToolStatus.FAILED)
                        .toolError(ToolError.TOOL_ARGUMENT_INVALID)
                        .reason(ex.getMessage())
                        .correction("请根据校验错误修正 spec 字段或核对大纲后重试。")
                        .build();
            }
            throw ex;
        }

        // 5. 记录本次编辑和净变更并返回完整规格
        Change change = changeService.recordChange(runState, FileType.SPEC, slideId, before, after);
        return Response.builder()
                .toolStatus(ToolStatus.COMPLETED)
                .change(change)
                .content(after.getValue())
                .build();
    }
}
