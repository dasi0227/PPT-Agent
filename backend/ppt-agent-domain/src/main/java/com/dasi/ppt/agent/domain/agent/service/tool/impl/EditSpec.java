package com.dasi.ppt.agent.domain.agent.service.tool.impl;

import com.dasi.ppt.agent.domain.agent.model.entity.Run;
import com.dasi.ppt.agent.domain.agent.model.entity.RunScope;
import com.dasi.ppt.agent.domain.agent.service.run.RunState;
import com.dasi.ppt.agent.domain.agent.service.run.enumeration.RunStatus;
import com.dasi.ppt.agent.domain.agent.service.tool.Tool;
import com.dasi.ppt.agent.domain.agent.service.tool.enumeration.ToolError;
import com.dasi.ppt.agent.domain.agent.service.tool.enumeration.ToolStatus;
import com.dasi.ppt.agent.domain.project.model.entity.Outline;
import com.dasi.ppt.agent.domain.project.model.entity.Spec;
import com.dasi.ppt.agent.domain.project.model.enumeration.FileType;
import com.dasi.ppt.agent.domain.project.model.enumeration.SlidePurpose;
import com.dasi.ppt.agent.domain.project.service.DeckService;
import com.dasi.ppt.agent.domain.shared.exception.BusinessException;
import com.dasi.ppt.agent.domain.shared.exception.ErrorCode;
import com.dasi.ppt.agent.domain.shared.gateway.IFileGateway;
import com.dasi.ppt.agent.domain.shared.service.PathService;
import com.dasi.ppt.agent.domain.shared.service.SchemaService;
import com.dasi.ppt.agent.domain.shared.util.HashUtil;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.RequiredArgsConstructor;
import lombok.experimental.SuperBuilder;
import org.springframework.stereotype.Component;

import java.nio.file.Path;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.CancellationException;

@Component("edit_spec")
@RequiredArgsConstructor
public class EditSpec implements Tool<EditSpec.Request> {

    private final IFileGateway fileGateway;
    private final PathService pathService;
    private final SchemaService schemaService;
    private final DeckService deckService;

    @Getter
    @SuperBuilder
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
    @NoArgsConstructor
    public static class Response extends Tool.ToolResponse {
        private Spec content;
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
                    .correction("请核对当前 outline 中的 slide_id，或先调用 edit_outline 创建该页面后再编写规格。")
                    .build();
        }

        // 3. 读取当前页面规格文件并校验已有文件的已读基准
        Path filePath = pathService.slideSpec(projectId, slideId);
        String fileName = filePath.getFileName().toString();
        byte[] currentBytes = fileGateway.readFile(filePath);
        String currentHash = HashUtil.contentHash(currentBytes);
        if (currentBytes != null) {
            String baselineHash = runState.getReadBaselines().get(fileName);
            if (baselineHash == null) {
                return Response.builder()
                        .toolStatus(ToolStatus.FAILED)
                        .toolError(ToolError.TOOL_EXECUTE_FAIL)
                        .reason("修改已有页面规格前尚未读取当前文件内容：" + fileName)
                        .correction("请先调用 read_deck 读取该页面的 spec 获取当前内容，再调用 edit_spec 修改。")
                        .build();
            }
            if (!baselineHash.equals(currentHash)) {
                return Response.builder()
                        .toolStatus(ToolStatus.FAILED)
                        .toolError(ToolError.TOOL_EXECUTE_FAIL)
                        .reason("页面规格自上次读取后已发生变化：" + fileName)
                        .correction("请先调用 read_deck 重新读取该页面的最新 spec 后，再调用 edit_spec 提交修改。")
                        .build();
            }
        }

        // 4. 解码旧值并按字段合并生成目标规格
        Spec current = schemaService.decode(FileType.SPEC, currentBytes, Spec.class);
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

        // 5. 写入前复核取消状态
        if (run.getRunStatus() == RunStatus.CANCELLING || run.getRunStatus() == RunStatus.CANCELLED) {
            throw new CancellationException();
        }

        // 6. 由 DeckService 在项目写锁内复核基准、校验格式与大纲并提交
        String contentHash;
        try {
            contentHash = deckService.saveSlideSpec(projectId, slideId, currentHash, spec, run.getId());
        } catch (BusinessException ex) {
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

        // 7. 更新已读基准并返回完整规格
        runState.getReadBaselines().put(fileName, contentHash);
        return Response.builder()
                .toolStatus(ToolStatus.COMPLETED)
                .content(spec)
                .build();
    }
}
