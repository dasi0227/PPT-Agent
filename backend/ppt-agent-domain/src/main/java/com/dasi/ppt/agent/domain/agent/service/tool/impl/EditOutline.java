package com.dasi.ppt.agent.domain.agent.service.tool.impl;

import com.dasi.ppt.agent.domain.agent.repository.IAgentRepository;
import com.dasi.ppt.agent.domain.agent.service.interaction.InteractionExecutor;
import com.dasi.ppt.agent.domain.agent.service.interaction.enumeration.InteractionDecision;
import com.dasi.ppt.agent.domain.agent.service.interaction.impl.EditInteraction;
import com.dasi.ppt.agent.domain.agent.service.run.entity.RunInfo;
import com.dasi.ppt.agent.domain.agent.service.run.entity.RunScope;
import com.dasi.ppt.agent.domain.agent.service.run.entity.RunState;
import com.dasi.ppt.agent.domain.agent.service.tool.Tool;
import com.dasi.ppt.agent.domain.agent.service.tool.enumeration.ToolError;
import com.dasi.ppt.agent.domain.agent.service.tool.enumeration.ToolStatus;
import com.dasi.ppt.agent.domain.project.service.ProjectService;
import com.dasi.ppt.agent.domain.shared.entity.Document;
import com.dasi.ppt.agent.domain.shared.entity.Outline;
import com.dasi.ppt.agent.domain.shared.enumeration.ErrorCode;
import com.dasi.ppt.agent.domain.shared.enumeration.FileType;
import com.dasi.ppt.agent.domain.shared.enumeration.OutlineNodeType;
import com.dasi.ppt.agent.domain.shared.exception.BusinessException;
import com.dasi.ppt.agent.domain.shared.service.DeckService;
import com.dasi.ppt.agent.domain.shared.service.PathService;
import com.dasi.ppt.agent.domain.shared.util.IdUtil;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.RequiredArgsConstructor;
import lombok.experimental.SuperBuilder;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.exc.MismatchedInputException;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

import static com.dasi.ppt.agent.domain.shared.enumeration.OutlineNodeType.*;
import static com.dasi.ppt.agent.domain.shared.exception.BusinessException.invalid;

@Component("edit_outline")
@RequiredArgsConstructor
public class EditOutline implements Tool<EditOutline.Request> {

    private static final String NEW_NODE_ID = "new";

    private final ProjectService projectService;
    private final PathService pathService;
    private final DeckService deckService;
    private final InteractionExecutor interactionExecutor;
    private final IAgentRepository agentRepository;
    private final ObjectMapper objectMapper;

    @Getter
    @SuperBuilder
    @AllArgsConstructor
    @NoArgsConstructor
    public static class Request extends Tool.ToolRequest {
        private List<Outline.Page> pages;
        private List<Outline.Chapter> chapters;
    }

    @Getter
    @SuperBuilder
    @AllArgsConstructor
    @NoArgsConstructor
    public static class Response extends Tool.ToolResponse {
        private Outline content;
    }

    @Override
    public Response execute(Request request) {
        // 1. 解析路径并读取当前大纲
        String toolCallId = request.getToolContext().getToolCall().id();
        String projectId = request.getToolContext().getProjectId();
        RunState runState = request.getToolContext().getRunState();
        RunInfo runInfo = runState.getRunInfo();
        String fileName = pathService.outline(projectId).getFileName().toString();
        Document<Outline> document = deckService.readOutline(projectId);
        String currentHash = document.getHash();

        // 2. 校验已有文件的已读基准
        if (currentHash != null) {
            String baselineHash = runState.getReadBaselines().get(fileName);
            if (baselineHash == null) {
                return Response.builder()
                        .toolStatus(ToolStatus.FAILED)
                        .toolError(ToolError.TOOL_EXECUTE_FAIL)
                        .reason("修改已有大纲前尚未读取当前文件内容：" + fileName)
                        .correction("请先调用 read_deck 读取 outline 获取当前内容，再调用 edit_outline 修改。")
                        .build();
            }
            if (!baselineHash.equals(currentHash)) {
                return Response.builder()
                        .toolStatus(ToolStatus.FAILED)
                        .toolError(ToolError.TOOL_EXECUTE_FAIL)
                        .reason("大纲自上次读取后已发生变化：" + fileName)
                        .correction("请先调用 read_deck 重新读取最新 outline 后，再调用 edit_outline 提交修改。")
                        .build();
            }
        }

        // 3. 在模型提交的节点上替换 new，已有 ID 必须来自当前大纲
        Outline current = document.getValue();
        Set<String> existingIds = current == null ? Set.of() : current.nodeIds();
        boolean requireApproval = runState.getRunConfig().isRequireEditApproval();
        Outline outline;
        try {
            outline = Outline.builder()
                    .pages(resolvePageIds(request.getPages(), existingIds))
                    .chapters(Objects.requireNonNullElse(request.getChapters(), List.of()))
                    .build();
            for (Outline.Chapter chapter : outline.getChapters()) {
                chapter.setId(resolveNodeId(chapter.getId(), CHAPTER, existingIds));
                chapter.setPages(resolvePageIds(chapter.getPages(), existingIds));
                chapter.setSections(Objects.requireNonNullElse(chapter.getSections(), List.of()));
                for (Outline.Section section : chapter.getSections()) {
                    section.setId(resolveNodeId(section.getId(), SECTION, existingIds));
                    section.setPages(resolvePageIds(section.getPages(), existingIds));
                }
            }
            if (requireApproval) {
                deckService.validateOutline(outline);
            }
        } catch (BusinessException ex) {
            if (ex.getErrorCode() != ErrorCode.INVALID_ARGUMENT) throw ex;
            return Response.builder()
                    .toolStatus(ToolStatus.FAILED)
                    .toolError(ToolError.TOOL_ARGUMENT_INVALID)
                    .reason(ex.getMessage())
                    .correction("请检查大纲层级，保留已有节点的 ID，避免重复，新增节点统一填写 \"new\"。")
                    .build();
        }

        // 4. 审批时展示已分配正式 ID 的提案
        Response.ResponseBuilder<?, ?> responseBuilder = Response.builder();
        if (requireApproval) {
            // 4.1 构造审批表单并阻塞等待用户答复
            EditInteraction.Form form = EditInteraction.Form.builder()
                    .resource(FileType.OUTLINE)
                    .base(current == null ? null : objectMapper.valueToTree(current))
                    .proposal(objectMapper.valueToTree(outline))
                    .build();
            EditInteraction editInteraction = EditInteraction.builder().form(form).build();
            EditInteraction.Answer answer = interactionExecutor.await(runState, toolCallId, editInteraction);
            responseBuilder.interactionDecision(answer.getInteractionDecision()).feedback(answer.getFeedback());

            // 4.2 用户拒绝时直接返回受阻结果，不写磁盘
            if (answer.getInteractionDecision() == InteractionDecision.REFUSE) {
                return responseBuilder
                        .toolStatus(ToolStatus.BLOCKED)
                        .reason("用户拒绝了大纲修改。")
                        .build();
            }

            // 4.3 校验修订稿并直接采用其中的正式 ID
            if (answer.getDraft() != null) {
                try {
                    outline = objectMapper.treeToValue(answer.getDraft(), Outline.class);
                    deckService.validateOutline(outline);
                } catch (BusinessException | MismatchedInputException ex) {
                    if (ex instanceof BusinessException business && business.getErrorCode() != ErrorCode.INVALID_ARGUMENT) {
                        throw ex;
                    }
                    return responseBuilder
                            .toolStatus(ToolStatus.FAILED)
                            .toolError(ToolError.TOOL_ARGUMENT_INVALID)
                            .reason("审批修订稿无效：" + ex.getMessage())
                            .correction("请核对修订稿的层级结构、节点类型及 ID 唯一性后重新提交。")
                            .build();
                }
            }
        }

        // 5. 提交前只校验定稿实际删除的页面，使用当前 Run 的授权范围
        Set<String> oldSlideIds = current == null ? Set.of() : current.slideIds();
        Set<String> finalSlideIds = outline.slideIds();
        RunScope runScope = runState.getRunScope();
        List<String> unauthorizedDeletes = oldSlideIds.stream()
                .filter(id -> !finalSlideIds.contains(id) && !runScope.getSlideIds().contains(id))
                .toList();
        if (!unauthorizedDeletes.isEmpty()) {
            return responseBuilder
                    .toolStatus(ToolStatus.FAILED)
                    .toolError(ToolError.OUT_OF_SCOPE)
                    .reason("当前授权范围不允许删除以下页面：" + String.join("、", unauthorizedDeletes))
                    .correction("请先调用 request_privilege 申请这些页面的权限，或在提交的大纲中保留未授权页面。")
                    .build();
        }

        // 6. 在项目锁内复核基准、校验结构并提交大纲及孤儿页面清理
        String contentHash;
        try {
            contentHash = projectService.saveOutline(projectId, currentHash, outline, runInfo.getId());
        } catch (BusinessException ex) {
            if (ex.getErrorCode() == ErrorCode.CONTENT_CONFLICT) {
                return responseBuilder
                        .toolStatus(ToolStatus.FAILED)
                        .toolError(ToolError.TOOL_EXECUTE_FAIL)
                        .reason(ex.getMessage())
                        .correction("文件在提交前已被其他操作修改，请先调用 read_deck 重新读取最新 outline 后重试。")
                        .build();
            }
            if (ex.getErrorCode() == ErrorCode.INVALID_ARGUMENT) {
                return responseBuilder
                        .toolStatus(ToolStatus.FAILED)
                        .toolError(ToolError.TOOL_ARGUMENT_INVALID)
                        .reason(ex.getMessage())
                        .correction("请根据校验错误修正 outline 后重试。")
                        .build();
            }
            throw ex;
        }

        // 7. 更新已读基准、同步页面授权并清理已删页面残留基准，返回完整定稿
        runState.getReadBaselines().put(fileName, contentHash);
        Set<String> updatedSlideIds = new LinkedHashSet<>(runState.getRunScope().getSlideIds());
        for (String slideId : oldSlideIds) {
            if (finalSlideIds.contains(slideId)) continue;
            updatedSlideIds.remove(slideId);
            runState.getReadBaselines().remove(pathService.slideSpec(projectId, slideId).getFileName().toString());
            runState.getReadBaselines().remove(pathService.slideHtml(projectId, slideId).getFileName().toString());
        }
        for (String slideId : finalSlideIds) {
            if (!oldSlideIds.contains(slideId)) updatedSlideIds.add(slideId);
        }
        RunScope updatedRunScope = RunScope.builder().slideIds(List.copyOf(updatedSlideIds)).build();
        agentRepository.updateRunScope(runInfo.getId(), updatedRunScope);
        runState.setRunScope(updatedRunScope);
        return responseBuilder
                .toolStatus(ToolStatus.COMPLETED)
                .content(outline)
                .build();
    }

    private List<Outline.Page> resolvePageIds(List<Outline.Page> pages, Set<String> existingIds) {
        if (pages == null) return List.of();
        for (Outline.Page page : pages) {
            page.setId(resolveNodeId(page.getId(), SLIDE, existingIds));
        }
        return pages;
    }

    private String resolveNodeId(String rawId, OutlineNodeType nodeType, Set<String> existingIds) {
        if (NEW_NODE_ID.equals(rawId)) {
            return switch (nodeType) {
                case CHAPTER -> IdUtil.genChapterId();
                case SECTION -> IdUtil.genSectionId();
                case SLIDE -> IdUtil.genSlideId();
            };
        }
        if (!existingIds.contains(rawId)) {
            throw invalid("未知 " + nodeType.getValue() + " ID：" + rawId);
        }
        return rawId;
    }
}
