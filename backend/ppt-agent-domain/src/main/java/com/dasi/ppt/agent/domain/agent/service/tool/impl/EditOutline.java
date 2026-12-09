package com.dasi.ppt.agent.domain.agent.service.tool.impl;

import com.dasi.ppt.agent.domain.agent.model.entity.Run;
import com.dasi.ppt.agent.domain.agent.model.entity.RunScope;
import com.dasi.ppt.agent.domain.agent.repository.IAgentRepository;
import com.dasi.ppt.agent.domain.agent.service.interaction.InteractionExecutor;
import com.dasi.ppt.agent.domain.agent.service.interaction.enumeration.InteractionDecision;
import com.dasi.ppt.agent.domain.agent.service.interaction.impl.EditInteraction;
import com.dasi.ppt.agent.domain.agent.service.run.RunState;
import com.dasi.ppt.agent.domain.agent.service.run.enumeration.RunStatus;
import com.dasi.ppt.agent.domain.agent.service.tool.Tool;
import com.dasi.ppt.agent.domain.agent.service.tool.enumeration.ToolError;
import com.dasi.ppt.agent.domain.agent.service.tool.enumeration.ToolStatus;
import com.dasi.ppt.agent.domain.project.model.entity.Outline;
import com.dasi.ppt.agent.domain.project.model.enumeration.FileType;
import com.dasi.ppt.agent.domain.project.model.enumeration.OutlineNodeType;
import com.dasi.ppt.agent.domain.project.service.DeckService;
import com.dasi.ppt.agent.domain.shared.exception.BusinessException;
import com.dasi.ppt.agent.domain.shared.exception.ErrorCode;
import com.dasi.ppt.agent.domain.shared.gateway.IFileGateway;
import com.dasi.ppt.agent.domain.shared.service.PathService;
import com.dasi.ppt.agent.domain.shared.service.SchemaService;
import com.dasi.ppt.agent.domain.shared.util.HashUtil;
import com.dasi.ppt.agent.domain.shared.util.IdUtil;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.RequiredArgsConstructor;
import lombok.experimental.SuperBuilder;
import org.springframework.stereotype.Component;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.CancellationException;

import static com.dasi.ppt.agent.domain.project.model.enumeration.OutlineNodeType.*;
import static com.dasi.ppt.agent.domain.shared.constant.SystemConstant.NEW_NODE_ID;
import static com.dasi.ppt.agent.domain.shared.exception.BusinessException.invalid;

@Component("edit_outline")
@RequiredArgsConstructor
public class EditOutline implements Tool<EditOutline.Request> {

    private final IFileGateway fileGateway;
    private final PathService pathService;
    private final SchemaService schemaService;
    private final DeckService deckService;
    private final InteractionExecutor interactionExecutor;
    private final IAgentRepository agentRepository;
    private final ObjectMapper objectMapper;

    @Getter
    @SuperBuilder
    @NoArgsConstructor
    public static class Request extends Tool.ToolRequest {
        private List<Outline.Page> pages;
        private List<Outline.Chapter> chapters;
    }

    @Getter
    @SuperBuilder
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
        Run run = runState.getRun();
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

        // 3.1 解码旧大纲并收集已有节点 ID 集合
        Outline current = schemaService.decode(FileType.OUTLINE, currentBytes, Outline.class);
        Set<String> existingIds = current != null ? current.nodeIds() : Set.of();

        Outline proposal;
        Set<String> seenIds = new HashSet<>();
        try {
            // 3.2 处理根节点直属页面，校验旧 ID 并为新页签发 id
            List<Outline.Page> rootPages = new ArrayList<>();
            for (Outline.Page page : Objects.requireNonNullElse(request.getPages(), List.<Outline.Page>of())) {
                String pageId = resolveNodeId(page.getId(), existingIds, seenIds, SLIDE);
                rootPages.add(Outline.Page.builder().id(pageId).title(page.getTitle()).build());
            }

            // 3.3 处理章、章内直属页、节及节内页面，校验旧 ID 并签发 id
            List<Outline.Chapter> chapters = new ArrayList<>();
            for (Outline.Chapter chapter : Objects.requireNonNullElse(request.getChapters(), List.<Outline.Chapter>of())) {
                String chapterId = resolveNodeId(chapter.getId(), existingIds, seenIds, CHAPTER);
                List<Outline.Page> chapterPages = new ArrayList<>();
                for (Outline.Page page : Objects.requireNonNullElse(chapter.getPages(), List.<Outline.Page>of())) {
                    String pageId = resolveNodeId(page.getId(), existingIds, seenIds, SLIDE);
                    chapterPages.add(Outline.Page.builder().id(pageId).title(page.getTitle()).build());
                }
                List<Outline.Section> sections = new ArrayList<>();
                for (Outline.Section section : Objects.requireNonNullElse(chapter.getSections(), List.<Outline.Section>of())) {
                    String sectionId = resolveNodeId(section.getId(), existingIds, seenIds, SECTION);
                    List<Outline.Page> sectionPages = new ArrayList<>();
                    for (Outline.Page page : Objects.requireNonNullElse(section.getPages(), List.<Outline.Page>of())) {
                        String pageId = resolveNodeId(page.getId(), existingIds, seenIds, SLIDE);
                        sectionPages.add(Outline.Page.builder().id(pageId).title(page.getTitle()).build());
                    }
                    sections.add(Outline.Section.builder().id(sectionId).title(section.getTitle()).pages(sectionPages).build());
                }
                chapters.add(Outline.Chapter.builder().id(chapterId).title(chapter.getTitle()).pages(chapterPages).sections(sections).build());
            }

            // 3.4 组装带正式节点 ID 的候选大纲
            proposal = Outline.builder().pages(rootPages).chapters(chapters).build();
        } catch (BusinessException ex) {
            return Response.builder()
                    .toolStatus(ToolStatus.FAILED)
                    .toolError(ToolError.TOOL_ARGUMENT_INVALID)
                    .reason(ex.getMessage())
                    .correction("请核对大纲中的节点 ID：已有节点必须原样保留原 ID 且不重复，新增节点统一填写 \"new\"。")
                    .build();
        }

        // 4. 预校验候选大纲结构与受限授权范围的删页保护
        // 4.1 校验完整 Schema 约束
        try {
            schemaService.validate(FileType.OUTLINE, objectMapper.writeValueAsBytes(proposal));
        } catch (BusinessException ex) {
            return Response.builder()
                    .toolStatus(ToolStatus.FAILED)
                    .toolError(ToolError.TOOL_ARGUMENT_INVALID)
                    .reason(ex.getMessage())
                    .correction("请检查 outline 的层级互斥约束、标题长度与节点数量上限后重试。")
                    .build();
        }
        // 4.2 校验不得删除授权范围外的已有页面
        if (current != null) {
            List<String> authorizedSlideIds;
            synchronized (runState) {
                authorizedSlideIds = List.copyOf(run.getRunScope().getSlideIds());
            }
            Set<String> retainedSlideIds = proposal.slideIds();
            List<String> unauthorizedDeletes = current.slideIds().stream()
                    .filter(slideId -> !retainedSlideIds.contains(slideId) && !authorizedSlideIds.contains(slideId))
                    .toList();
            if (!unauthorizedDeletes.isEmpty()) {
                return Response.builder()
                        .toolStatus(ToolStatus.FAILED)
                        .toolError(ToolError.OUT_OF_SCOPE)
                        .reason("当前授权范围不允许删除以下页面：" + String.join("、", unauthorizedDeletes))
                        .correction("请先调用 request_privilege 申请这些页面的权限，或在提交的大纲中保留未授权页面。")
                        .build();
            }
        }

        // 5. 按设置发起资料审批，并合并用户在审批中的修订
        Outline outline = proposal;
        String feedback = null;
        InteractionDecision interactionDecision = null;
        if (runState.getRunConfig().isRequireEditApproval()) {
            // 5.1 构造审批表单并阻塞等待用户答复
            EditInteraction.Form form = EditInteraction.Form.builder()
                    .resource(FileType.OUTLINE)
                    .base(current == null ? null : objectMapper.valueToTree(current))
                    .proposal(objectMapper.valueToTree(proposal))
                    .build();
            EditInteraction editInteraction = EditInteraction.builder().form(form).build();
            EditInteraction.Answer answer = interactionExecutor.await(run, toolCallId, editInteraction);
            interactionDecision = answer.getInteractionDecision();
            feedback = answer.getFeedback();

            // 5.2 用户拒绝时直接返回受阻结果，不写磁盘
            if (interactionDecision == InteractionDecision.REFUSE) {
                return Response.builder()
                        .toolStatus(ToolStatus.BLOCKED)
                        .interactionDecision(InteractionDecision.REFUSE)
                        .reason("用户拒绝了大纲修改。")
                        .feedback(feedback)
                        .build();
            }

            // 5.3 用户批准且提交修订稿时，解析并覆盖为最终定稿
            if (answer.getDraft() != null) {
                try {
                    outline = objectMapper.treeToValue(answer.getDraft(), Outline.class);
                } catch (JacksonException ex) {
                    return Response.builder()
                            .toolStatus(ToolStatus.FAILED)
                            .toolError(ToolError.TOOL_ARGUMENT_INVALID)
                            .reason("审批修订稿格式无效：" + ex.getMessage())
                            .correction("请让用户重新核对 outline 字段格式后提交。")
                            .build();
                }
            }
        }

        // 6. 写入前复核取消状态
        if (run.getRunStatus() == RunStatus.CANCELLING || run.getRunStatus() == RunStatus.CANCELLED) {
            throw new CancellationException();
        }

        // 7. 由 DeckService 在项目写锁内复核基准、校验结构并原子提交（含孤儿页面清理）
        String contentHash;
        try {
            contentHash = deckService.saveOutline(projectId, currentHash, outline, run.getId());
        } catch (BusinessException ex) {
            if (ex.getErrorCode() == ErrorCode.CONTENT_CONFLICT) {
                return Response.builder()
                        .toolStatus(ToolStatus.FAILED)
                        .toolError(ToolError.TOOL_EXECUTE_FAIL)
                        .reason(ex.getMessage())
                        .correction("文件在提交前已被其他操作修改，请先调用 read_deck 重新读取最新 outline 后重试。")
                        .build();
            }
            if (ex.getErrorCode() == ErrorCode.INVALID_ARGUMENT) {
                return Response.builder()
                        .toolStatus(ToolStatus.FAILED)
                        .toolError(ToolError.TOOL_ARGUMENT_INVALID)
                        .reason(ex.getMessage())
                        .correction("请根据校验错误修正 outline 后重试。")
                        .build();
            }
            throw ex;
        }

        // 8. 更新已读基准、同步页面授权并清理已删页面残留基准，返回完整定稿
        runState.getReadBaselines().put(fileName, contentHash);
        Set<String> oldSlideIds = current != null ? current.slideIds() : Set.of();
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
            synchronized (runState) {
                Set<String> updatedSlideIds = new LinkedHashSet<>(run.getRunScope().getSlideIds());
                boolean scopeChanged = updatedSlideIds.removeAll(removedSlideIds);
                scopeChanged |= updatedSlideIds.addAll(addedSlideIds);
                if (scopeChanged) {
                    RunScope updatedRunScope = RunScope.builder().slideIds(List.copyOf(updatedSlideIds)).build();
                    agentRepository.updateRunScope(run.getId(), updatedRunScope);
                    run.setRunScope(updatedRunScope);
                }
            }
        }
        return Response.builder()
                .toolStatus(ToolStatus.COMPLETED)
                .interactionDecision(interactionDecision)
                .feedback(feedback)
                .content(outline)
                .build();
    }

    private String resolveNodeId(
            String rawId,
            Set<String> existingIds,
            Set<String> seenIds,
            OutlineNodeType nodeType
    ) {
        if (NEW_NODE_ID.equals(rawId)) {
            do {
                rawId = switch (nodeType) {
                    case CHAPTER -> IdUtil.genChapterId();
                    case SECTION -> IdUtil.genSectionId();
                    case SLIDE -> IdUtil.genSlideId();
                };
            } while (existingIds.contains(rawId) || !seenIds.add(rawId));
            return rawId;
        }
        if (!existingIds.contains(rawId)) {
            throw invalid("未知 " + nodeType.getValue() + " ID：" + rawId);
        }
        if (!seenIds.add(rawId)) {
            throw invalid("重复 " + nodeType.getValue() + " ID：" + rawId);
        }
        return rawId;
    }
}
