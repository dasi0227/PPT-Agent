package com.dasi.ppt.agent.domain.agent.service.change;

import com.dasi.ppt.agent.domain.agent.service.run.entity.RunState;
import com.dasi.ppt.agent.domain.agent.service.change.entity.Change;
import com.dasi.ppt.agent.domain.agent.service.change.enumeration.DiffType;
import com.dasi.ppt.agent.domain.shared.entity.Document;
import com.dasi.ppt.agent.domain.shared.entity.Outline;
import com.dasi.ppt.agent.domain.agent.service.change.enumeration.ChangeType;
import com.dasi.ppt.agent.domain.shared.enumeration.FileType;
import com.dasi.ppt.agent.domain.shared.enumeration.OutlineNodeType;
import com.github.difflib.DiffUtils;
import com.github.difflib.algorithm.myers.MyersDiffWithLinearSpace;
import com.github.difflib.patch.AbstractDelta;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

import static com.dasi.ppt.agent.domain.project.model.enumeration.DiffRowType.*;
import static com.dasi.ppt.agent.domain.shared.service.PathService.documentName;

@Service
@RequiredArgsConstructor
public class ChangeService {

    private static final int CONTEXT_LINES = 2;

    private final ObjectMapper objectMapper;

    /** 记录已提交的文稿变更，返回本次编辑的差异。 */
    public <T> Change recordChange(RunState runState, FileType fileType, String slideId, Document<T> before, Document<T> after) {
        // 1. 比较提交前后的内容，更新已读基准
        String fileName = documentName(fileType, slideId);
        Change change = diff(fileType, slideId, before.getSource(), after.getSource());
        runState.getReadBaselines().put(fileName, after.getHash());

        // 2. 相对 Run 受理时的原文计算净差异，内容复原时移除条目
        String baseline = runState.getReviewBaselines().get(fileName);
        runState.getFileChanges().compute(fileName, (name, existing) -> Objects.equals(baseline, before.getSource())
                ? change : diff(fileType, slideId, baseline, after.getSource()));

        // 3. 页面移出大纲即视为移除其规格和 HTML，独立于磁盘清理结果
        if (fileType == FileType.OUTLINE && before.getValue() instanceof Outline previous) {
            Outline current = (Outline) after.getValue();
            Set<String> removedSlideIds = previous.slideIds();
            removedSlideIds.removeAll(current.slideIds());
            for (String removedSlideId : removedSlideIds) {
                runState.getRenderBaselines().remove(removedSlideId);
                for (FileType part : List.of(FileType.SPEC, FileType.HTML)) {
                    String name = documentName(part, removedSlideId);
                    runState.getReadBaselines().remove(name);
                    runState.getFileChanges().compute(name, (key, existing) ->
                            diff(part, removedSlideId, runState.getReviewBaselines().get(key), null));
                }
            }
        }
        return change;
    }

    private Change diff(FileType fileType, String slideId, String before, String after) {
        // 1. 缺失文件以 null 表示，空字符串仍是已存在的文件
        if (Objects.equals(before, after)) return null;
        ChangeType changeType = before == null ? ChangeType.ADDED : after == null ? ChangeType.DELETED : ChangeType.MODIFIED;
        ObjectNode details = objectMapper.createObjectNode();

        // 2. 按文稿类型生成字段、结构或文本差异
        switch (DiffType.fromFileType(fileType)) {
            case FIELDS -> {
                ArrayNode fields = details.putArray("fields");
                diffFields(fields, "", before == null ? objectMapper.createObjectNode() : objectMapper.readTree(before),
                        after == null ? objectMapper.createObjectNode() : objectMapper.readTree(after));
                if (fields.isEmpty() && changeType == ChangeType.MODIFIED) return null;
            }
            case OUTLINE -> {
                // 2.1 用节点 ID、父级和标题对齐，插入页面引起的后续页码顺延不算修改
                List<ObjectNode> oldRows = outlineRows(before);
                List<ObjectNode> newRows = outlineRows(after);
                ArrayNode groups = details.putArray("groups");
                for (AbstractDelta<ObjectNode> delta : DiffUtils.diff(oldRows, newRows, (left, right) ->
                        left.get("id").equals(right.get("id")) && left.get("parent").equals(right.get("parent"))
                                && left.get("title").equals(right.get("title"))).getDeltas()) {
                    ArrayNode rows = groups.addObject().putArray("rows");
                    for (ObjectNode row : delta.getSource().getLines()) {
                        rows.add(row.retain("node", "depth", "title", "order").put("type", REMOVED.getValue()));
                    }
                    for (ObjectNode row : delta.getTarget().getLines()) {
                        rows.add(row.retain("node", "depth", "title", "order").put("type", ADDED.getValue()));
                    }
                }
                if (groups.isEmpty() && changeType == ChangeType.MODIFIED) return null;
            }
            case TEXT -> {
                // 2.2 合并上下文重叠的差异块，分别保留旧、新行号
                List<String> oldLines = before == null ? List.of() : List.of(before.split("\n", -1));
                List<String> newLines = after == null ? List.of() : List.of(after.split("\n", -1));
                List<AbstractDelta<String>> deltas = DiffUtils.diff(oldLines, newLines, new MyersDiffWithLinearSpace<>()).getDeltas();
                ArrayNode hunks = details.putArray("hunks");
                for (int i = 0; i < deltas.size(); ) {
                    AbstractDelta<String> first = deltas.get(i);
                    int leading = Math.min(CONTEXT_LINES, first.getSource().getPosition());
                    int oldStart = first.getSource().getPosition() - leading;
                    int newStart = first.getTarget().getPosition() - leading;
                    int oldIndex = oldStart;
                    int newIndex = newStart;
                    ObjectNode hunk = hunks.addObject();
                    ArrayNode rows = hunk.putArray("rows");
                    do {
                        AbstractDelta<String> delta = deltas.get(i++);
                        while (oldIndex < delta.getSource().getPosition()) {
                            rows.addObject().put("type", CONTEXT.getValue()).put("text", oldLines.get(oldIndex))
                                    .put("old_line", ++oldIndex).put("new_line", ++newIndex);
                        }
                        for (String line : delta.getSource().getLines()) {
                            rows.addObject().put("type", REMOVED.getValue()).put("text", line).put("old_line", ++oldIndex);
                        }
                        for (String line : delta.getTarget().getLines()) {
                            rows.addObject().put("type", ADDED.getValue()).put("text", line).put("new_line", ++newIndex);
                        }
                    } while (i < deltas.size() && deltas.get(i).getSource().getPosition() - oldIndex <= 2 * CONTEXT_LINES);
                    int end = Math.min(oldIndex + CONTEXT_LINES, oldLines.size());
                    while (oldIndex < end) {
                        rows.addObject().put("type", CONTEXT.getValue()).put("text", oldLines.get(oldIndex))
                                .put("old_line", ++oldIndex).put("new_line", ++newIndex);
                    }
                    hunk.put("old_start", oldIndex == oldStart ? oldStart : oldStart + 1).put("old_count", oldIndex - oldStart)
                            .put("new_start", newIndex == newStart ? newStart : newStart + 1).put("new_count", newIndex - newStart);
                }
            }
        }
        return Change.builder().fileType(fileType).slideId(slideId).changeType(changeType).details(details).build();
    }

    private void diffFields(ArrayNode fields, String prefix, JsonNode before, JsonNode after) {
        // 1. 递归到具体字段，列表只保留实际增删的条目
        Set<String> names = new LinkedHashSet<>(before.propertyNames());
        names.addAll(after.propertyNames());
        for (String name : names) {
            JsonNode oldValue = before.path(name);
            JsonNode newValue = after.path(name);
            if (oldValue.equals(newValue)) continue;
            String field = prefix + name;
            if (oldValue.isObject() || newValue.isObject()) {
                diffFields(fields, field + ".", oldValue, newValue);
                continue;
            }
            List<AbstractDelta<JsonNode>> deltas = DiffUtils.diff(fieldValues(oldValue), fieldValues(newValue)).getDeltas();
            if (deltas.isEmpty()) continue;
            ArrayNode rows = fields.addObject().put("field", field).putArray("rows");
            for (AbstractDelta<JsonNode> delta : deltas) {
                for (JsonNode value : delta.getSource().getLines()) {
                    rows.addObject().put("type", REMOVED.getValue()).put("value", value.toString());
                }
                for (JsonNode value : delta.getTarget().getLines()) {
                    rows.addObject().put("type", ADDED.getValue()).put("value", value.toString());
                }
            }
        }
    }

    private List<JsonNode> fieldValues(JsonNode value) {
        if (value.isMissingNode()) return List.of();
        return value.isArray() ? List.copyOf(value.values()) : List.of(value);
    }

    private List<ObjectNode> outlineRows(String source) {
        // 1. 按放映顺序展开章、节和页面
        List<ObjectNode> rows = new ArrayList<>();
        if (source != null) appendOutlineRows(rows, objectMapper.readTree(source), 0, 0);
        return rows;
    }

    private int appendOutlineRows(List<ObjectNode> rows, JsonNode parent, int depth, int order) {
        // 1. 页码跨章节连续，父节点 ID 只用于识别跨层级移动
        String parentId = parent.path("id").asString("");
        for (JsonNode page : parent.path("pages")) {
            rows.add(objectMapper.createObjectNode().put("id", page.get("id").asString()).put("parent", parentId)
                    .put("node", OutlineNodeType.SLIDE.getValue()).put("depth", depth)
                    .put("title", page.get("title").asString()).put("order", ++order));
        }
        for (JsonNode chapter : parent.path("chapters")) {
            rows.add(objectMapper.createObjectNode().put("id", chapter.get("id").asString()).put("parent", parentId)
                    .put("node", OutlineNodeType.CHAPTER.getValue()).put("depth", depth).put("title", chapter.get("title").asString()));
            order = appendOutlineRows(rows, chapter, depth + 1, order);
        }
        for (JsonNode section : parent.path("sections")) {
            rows.add(objectMapper.createObjectNode().put("id", section.get("id").asString()).put("parent", parentId)
                    .put("node", OutlineNodeType.SECTION.getValue()).put("depth", depth).put("title", section.get("title").asString()));
            order = appendOutlineRows(rows, section, depth + 1, order);
        }
        return order;
    }
}
