package com.dasi.ppt.agent.domain.agent.service.action.enumeration;

import com.dasi.ppt.agent.domain.shared.enumeration.SessionChangeArea;
import com.dasi.ppt.agent.domain.shared.exception.BusinessException;
import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;
import lombok.AllArgsConstructor;
import lombok.Getter;

import java.util.List;

@Getter
@AllArgsConstructor
public enum ActionType {
    RENAME("rename"),
    POLISH("polish"),
    HANDOFF("handoff"),
    COMPACT("compact"),
    COMMIT("commit"),
    SUGGEST("suggest");

    @JsonValue
    private final String value;

    /** 获取操作提交后需要刷新的会话区域。 */
    public List<SessionChangeArea> getSessionChangeAreas() {
        return switch (this) {
            case RENAME, SUGGEST -> List.of(SessionChangeArea.STATE);
            case POLISH, HANDOFF, COMPACT, COMMIT -> List.of(SessionChangeArea.STATE, SessionChangeArea.HISTORY);
        };
    }

    @JsonCreator
    public static ActionType fromValue(String value) {
        for (ActionType candidate : values()) {
            if (candidate.value.equals(value)) {
                return candidate;
            }
        }
        throw BusinessException.invalid(ActionType.class, value);
    }
}
