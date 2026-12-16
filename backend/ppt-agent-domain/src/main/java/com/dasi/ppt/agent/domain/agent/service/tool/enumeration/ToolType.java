package com.dasi.ppt.agent.domain.agent.service.tool.enumeration;

import com.dasi.ppt.agent.domain.shared.exception.BusinessException;
import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;
import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public enum ToolType {
    // 主循环可执行工具
    READ_DECK("read_deck"),
    VIEW_SLIDE("view_slide"),
    LOAD_SKILL("load_skill"),
    LOAD_COMPONENT("load_component"),
    EDIT_META("edit_meta"),
    EDIT_CONSTRAINT("edit_constraint"),
    EDIT_OUTLINE("edit_outline"),
    EDIT_SPEC("edit_spec"),
    EDIT_HTML("edit_html"),
    RUN_COMMAND("run_command"),
    RENDER_SLIDE("render_slide"),
    REVIEW_DECK("review_deck"),
    ASK_USER("ask_user"),
    CREATE_PLAN("create_plan"),
    UPDATE_PLAN("update_plan"),
    REQUEST_PRIVILEGE("request_privilege"),

    // 仅用于约束模型输出
    COMPACT_CONTEXT("compact_context"),
    GIT_COMMIT("git_commit"),
    HANDOFF_THREAD("handoff_thread"),
    POLISH_INSTRUCTION("polish_instruction"),
    RENAME_THREAD("rename_thread"),
    SUGGEST_REQUEST("suggest_request");

    @JsonValue
    private final String value;

    @JsonCreator
    public static ToolType fromValue(String value) {
        for (ToolType candidate : values()) {
            if (candidate.value.equals(value)) {
                return candidate;
            }
        }
        throw BusinessException.invalid(ToolType.class, value);
    }
}
