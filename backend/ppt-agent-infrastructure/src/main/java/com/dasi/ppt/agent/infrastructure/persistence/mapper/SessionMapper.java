package com.dasi.ppt.agent.infrastructure.persistence.mapper;

import com.dasi.ppt.agent.infrastructure.persistence.po.SessionPo;

import org.apache.ibatis.annotations.Param;

import java.util.List;

public interface SessionMapper {

    /** 按 ID 查询会话。 */
    SessionPo findSession(String sessionId);

    /** 按会话 ID 查询当前标题。 */
    String findSessionTitle(String sessionId);

    /** 查询项目下的全部会话。 */
    List<SessionPo> listProjectSessions(String projectId);

    /** 新增会话。 */
    int insertSession(SessionPo session);

    /** 更新会话标题。 */
    void updateSessionTitle(@Param("sessionId") String sessionId, @Param("title") String title, @Param("updatedAt") long updatedAt);

    /** 仅写入改名操作生成的会话标题。 */
    void updateSessionTitleForAction(@Param("sessionId") String sessionId, @Param("title") String title);

    /** 更新会话方案并递增版本号。 */
    int updateSessionPlan(@Param("sessionId") String sessionId, @Param("plan") String plan, @Param("updatedAt") long updatedAt);

    /** 递增会话版本号并更新会话时间。 */
    int advanceRevisionAndUpdateTime(@Param("sessionId") String sessionId, @Param("updatedAt") long updatedAt);

    /** 按预期版本递增会话版本号。 */
    int advanceSessionRevision(@Param("sessionId") String sessionId, @Param("expectedRevision") int expectedRevision);
}
