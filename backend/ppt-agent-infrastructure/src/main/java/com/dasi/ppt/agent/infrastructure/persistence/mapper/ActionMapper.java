package com.dasi.ppt.agent.infrastructure.persistence.mapper;

import com.dasi.ppt.agent.infrastructure.persistence.po.ActionPo;
import org.apache.ibatis.annotations.Param;

public interface ActionMapper {

    /** 查询操作记录的状态。 */
    String findStatus(String actionId);

    /** 按预期状态更新操作记录。 */
    int updateAction(@Param("action") ActionPo action, @Param("expectedStatus") String expectedStatus);

    /** 判断指定建议操作是否为当前最新建议。 */
    boolean isLatestSuggestion(@Param("sessionId") String sessionId, @Param("actionId") String actionId,
                               @Param("lastInstructionId") String lastInstructionId);
}
