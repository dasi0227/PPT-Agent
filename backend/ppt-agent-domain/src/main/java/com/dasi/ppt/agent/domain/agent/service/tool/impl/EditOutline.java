package com.dasi.ppt.agent.domain.agent.service.tool.impl;

import com.dasi.ppt.agent.domain.agent.service.run.entity.RunInfo;
import com.dasi.ppt.agent.domain.agent.service.run.entity.RunScope;
import com.dasi.ppt.agent.domain.agent.repository.IAgentRepository;
import com.dasi.ppt.agent.domain.agent.service.interaction.InteractionExecutor;
import com.dasi.ppt.agent.domain.agent.service.interaction.enumeration.InteractionDecision;
import com.dasi.ppt.agent.domain.agent.service.interaction.impl.EditInteraction;
import com.dasi.ppt.agent.domain.agent.service.run.entity.RunState;
import com.dasi.ppt.agent.domain.agent.service.tool.Tool;
import com.dasi.ppt.agent.domain.agent.service.tool.enumeration.ToolError;
import com.dasi.ppt.agent.domain.agent.service.tool.enumeration.ToolStatus;
import com.dasi.ppt.agent.domain.project.model.entity.Outline;
import com.dasi.ppt.agent.domain.shared.enumeration.FileType;
import com.dasi.ppt.agent.domain.project.model.enumeration.OutlineNodeType;
import com.dasi.ppt.agent.domain.project.service.DeckService;
import com.dasi.ppt.agent.domain.shared.exception.BusinessException;
import com.dasi.ppt.agent.domain.shared.enumeration.ErrorCode;
import com.dasi.ppt.agent.domain.shared.gateway.IFileGateway;
import com.dasi.ppt.agent.domain.shared.service.PathService;
import com.dasi.ppt.agent.domain.shared.service.SchemaService;
import com.dasi.ppt.agent.domain.shared.util.HashUtil;
import com.dasi.ppt.agent.domain.shared.util.IdUtil;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.RequiredArgsConstructor;
import lombok.experimental.SuperBuilder;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.exc.MismatchedInputException;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

import static com.dasi.ppt.agent.domain.project.model.enumeration.OutlineNodeType.*;
import static com.dasi.ppt.agent.domain.shared.exception.BusinessException.invalid;

@Component("edit_outline")
@RequiredArgsConstructor
public class EditOutline implements Tool<EditOutline.Request> {

    private static final String NEW_NODE_ID = "new";

    private final IFileGateway fileGateway;
    private final PathService pathService;
    private final SchemaService schemaService;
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
        Path filePath = pathService.outline(projectId);
        String fileName = filePath.getFileName().toString();
        byte[] currentBytes = fileGateway.readFile(filePath);
        String currentHash = HashUtil.contentHash(currentBytes);

        // 2. 校验已有文件的已读基准
        if (currentBytes != null) {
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

        // 3. 保留原大纲的节点身份，为模型标记为 new 的节点签发正式 ID
        Outline current = schemaService.decode(FileType.OUTLINE, currentBytes, Outline.class);
        Set<String> existingIds = current == null ? Set.of() : current.nodeIds();
        Set<String> oldSlideIds = current == null ? Set.of() : current.slideIds();
        Outline proposal;
        try {
            proposal = resolveOutline(request.getPages(), request.getChapters(), existingIds, false);
        } catch (BusinessException ex) {
            return Response.builder()
                    .toolStatus(ToolStatus.FAILED)
                    .toolError(ToolError.TOOL_ARGUMENT_INVALID)
                    .reason(ex.getMessage())
                    .correction("请保留已有节点的 ID，避免重复，新增节点统一填写 \"new\"。")
                    .build();
        }

        // 4. 提交审批前校验提案结构和删页授权
        try {
            schemaService.validate(FileType.OUTLINE, objectMapper.writeValueAsBytes(proposal));
        } catch (BusinessException ex) {
            if (ex.getErrorCode() != ErrorCode.INVALID_ARGUMENT) {
                throw ex;
            }
            return Response.builder()
                    .toolStatus(ToolStatus.FAILED)
                    .toolError(ToolError.TOOL_ARGUMENT_INVALID)
                    .reason(ex.getMessage())
                    .correction("请检查 outline 的层级互斥约束、标题长度与节点数量上限后重试。")
                    .build();
        }
        Response.ResponseBuilder<?, ?> responseBuilder = Response.builder();
        Response scopeFailure = checkSlideDeletions(oldSlideIds, proposal, runState.getRunScope(), responseBuilder);
        if (scopeFailure != null) {
            return scopeFailure;
        }

        // 5. 按设置发起资料审批，并合并用户在审批中的修订
        Outline outline = proposal;
        if (runState.getRunConfig().isRequireEditApproval()) {
            // 5.1 构造审批表单并阻塞等待用户答复
            EditInteraction.Form form = EditInteraction.Form.builder()
                    .resource(FileType.OUTLINE)
                    .base(current == null ? null : objectMapper.valueToTree(current))
                    .proposal(objectMapper.valueToTree(proposal))
                    .build();
            EditInteraction editInteraction = EditInteraction.builder().form(form).build();
            EditInteraction.Answer answer = interactionExecutor.await(runState, toolCallId, editInteraction);
            responseBuilder.interactionDecision(answer.getInteractionDecision()).feedback(answer.getFeedback());

            // 5.2 用户拒绝时直接返回受阻结果，不写磁盘
            if (answer.getInteractionDecision() == InteractionDecision.REFUSE) {
                return responseBuilder
                        .toolStatus(ToolStatus.BLOCKED)
                        .reason("用户拒绝了大纲修改。")
                        .build();
            }

            // 5.3 修订稿须先符合完整大纲的结构和 ID 类型，用户新增节点再由后端签发 ID
            if (answer.getDraft() != null) {
                try {
                    schemaService.validate(FileType.OUTLINE, objectMapper.writeValueAsBytes(answer.getDraft()));
                    Outline draft = objectMapper.treeToValue(answer.getDraft(), Outline.class);
                    Set<String> issuedIds = new HashSet<>(existingIds);
                    issuedIds.addAll(proposal.nodeIds());
                    outline = resolveOutline(draft.getPages(), draft.getChapters(), issuedIds, true);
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

            // 5.4 审批期间授权或定稿可能变化，按原大纲与最终定稿复核实际删页
            scopeFailure = checkSlideDeletions(oldSlideIds, outline, runState.getRunScope(), responseBuilder);
            if (scopeFailure != null) {
                return scopeFailure;
            }
        }

        // 6. 由 DeckService 复核基准、校验结构并提交大纲及孤儿页面清理
        String contentHash;
        try {
            contentHash = deckService.saveOutline(projectId, currentHash, outline, runInfo.getId());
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
        Set<String> finalSlideIds = outline.slideIds();
        List<String> addedSlideIds = finalSlideIds.stream()
                .filter(slideId -> !oldSlideIds.contains(slideId))
                .toList();
        List<String> removedSlideIds = oldSlideIds.stream()
                .filter(slideId -> !finalSlideIds.contains(slideId))
                .toList();
        for (String removedSlideId : removedSlideIds) {
            runState.getReadBaselines().remove(pathService.slideSpec(projectId, removedSlideId).getFileName().toString());
            runState.getReadBaselines().remove(pathService.slideHtml(projectId, removedSlideId).getFileName().toString());
        }
        if (!addedSlideIds.isEmpty() || !removedSlideIds.isEmpty()) {
            Set<String> updatedSlideIds = new LinkedHashSet<>(runState.getRunScope().getSlideIds());
            boolean scopeChanged = updatedSlideIds.removeAll(removedSlideIds);
            scopeChanged |= updatedSlideIds.addAll(addedSlideIds);
            if (scopeChanged) {
                RunScope updatedRunScope = RunScope.builder().slideIds(List.copyOf(updatedSlideIds)).build();
                agentRepository.updateRunScope(runInfo.getId(), updatedRunScope);
                runState.setRunScope(updatedRunScope);
            }
        }
        return responseBuilder
                .toolStatus(ToolStatus.COMPLETED)
                .content(outline)
                .build();
    }

    private Outline resolveOutline(
            List<Outline.Page> pages,
            List<Outline.Chapter> chapters,
            Set<String> issuedIds,
            boolean draft
    ) {
        Set<String> seenIds = new HashSet<>();
        List<Outline.Page> rootPages = resolvePages(pages, issuedIds, seenIds, draft);
        List<Outline.Chapter> resolvedChapters = new ArrayList<>();
        for (Outline.Chapter chapter : Objects.requireNonNullElse(chapters, List.<Outline.Chapter>of())) {
            String chapterId = resolveNodeId(chapter.getId(), CHAPTER, issuedIds, seenIds, draft);
            List<Outline.Page> chapterPages = resolvePages(chapter.getPages(), issuedIds, seenIds, draft);
            List<Outline.Section> sections = new ArrayList<>();
            for (Outline.Section section : Objects.requireNonNullElse(chapter.getSections(), List.<Outline.Section>of())) {
                sections.add(Outline.Section.builder()
                        .id(resolveNodeId(section.getId(), SECTION, issuedIds, seenIds, draft))
                        .title(section.getTitle())
                        .pages(resolvePages(section.getPages(), issuedIds, seenIds, draft))
                        .build());
            }
            resolvedChapters.add(Outline.Chapter.builder()
                    .id(chapterId)
                    .title(chapter.getTitle())
                    .pages(chapterPages)
                    .sections(sections)
                    .build());
        }
        return Outline.builder().pages(rootPages).chapters(resolvedChapters).build();
    }

    private List<Outline.Page> resolvePages(
            List<Outline.Page> pages,
            Set<String> issuedIds,
            Set<String> seenIds,
            boolean draft
    ) {
        List<Outline.Page> resolvedPages = new ArrayList<>();
        for (Outline.Page page : Objects.requireNonNullElse(pages, List.<Outline.Page>of())) {
            resolvedPages.add(Outline.Page.builder()
                    .id(resolveNodeId(page.getId(), SLIDE, issuedIds, seenIds, draft))
                    .title(page.getTitle())
                    .build());
        }
        return resolvedPages;
    }

    private String resolveNodeId(
            String rawId,
            OutlineNodeType nodeType,
            Set<String> issuedIds,
            Set<String> seenIds,
            boolean draft
    ) {
        // 模型可多次使用 new，修订稿中每个临时 ID 只允许出现一次
        if (!NEW_NODE_ID.equals(rawId)) {
            if (!seenIds.add(rawId)) {
                throw invalid("重复 " + nodeType.getValue() + " ID：" + rawId);
            }
            if (issuedIds.contains(rawId)) {
                return rawId;
            }
            if (!draft) {
                throw invalid("未知 " + nodeType.getValue() + " ID：" + rawId);
            }
        }

        String id;
        do {
            id = switch (nodeType) {
                case CHAPTER -> IdUtil.genChapterId();
                case SECTION -> IdUtil.genSectionId();
                case SLIDE -> IdUtil.genSlideId();
            };
        } while (issuedIds.contains(id) || !seenIds.add(id));
        return id;
    }

    private Response checkSlideDeletions(
            Set<String> oldSlideIds,
            Outline outline,
            RunScope runScope,
            Response.ResponseBuilder<?, ?> responseBuilder
    ) {
        Set<String> retainedSlideIds = outline.slideIds();
        List<String> unauthorizedDeletes = oldSlideIds.stream()
                .filter(id -> !retainedSlideIds.contains(id) && !runScope.getSlideIds().contains(id))
                .toList();
        if (unauthorizedDeletes.isEmpty()) {
            return null;
        }
        return responseBuilder
                .toolStatus(ToolStatus.FAILED)
                .toolError(ToolError.OUT_OF_SCOPE)
                .reason("当前授权范围不允许删除以下页面：" + String.join("、", unauthorizedDeletes))
                .correction("请先调用 request_privilege 申请这些页面的权限，或在提交的大纲中保留未授权页面。")
                .build();
    }
}
