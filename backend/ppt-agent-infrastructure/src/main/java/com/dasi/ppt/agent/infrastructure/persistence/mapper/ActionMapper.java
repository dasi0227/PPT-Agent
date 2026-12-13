package com.dasi.ppt.agent.infrastructure.persistence.mapper;

import com.dasi.ppt.agent.infrastructure.persistence.po.ActionPo;
import org.apache.ibatis.annotations.Param;

public interface ActionMapper {

    String findStatus(String actionId);

    int updateAction(@Param("action") ActionPo action, @Param("expectedStatus") String expectedStatus);

    boolean isLatestSuggestion(@Param("sessionId") String sessionId, @Param("actionId") String actionId,
                               @Param("lastInstructionId") String lastInstructionId);
}
