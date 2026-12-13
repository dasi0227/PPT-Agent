package com.dasi.ppt.agent.infrastructure.persistence.mapper;

import com.dasi.ppt.agent.infrastructure.persistence.po.SessionPo;

import org.apache.ibatis.annotations.Param;

import java.util.List;

public interface SessionMapper {

    boolean exists(String sessionId);

    String findProjectId(String sessionId);

    List<String> listProjectSessionIds(String projectId);

    SessionPo findSession(String sessionId);

    List<SessionPo> listProjectSessions(String projectId);

    void insertSession(SessionPo session);

    void updateSessionTitle(@Param("sessionId") String sessionId, @Param("title") String title, @Param("updatedAt") long updatedAt);

    long updateSessionPlan(@Param("sessionId") String sessionId, @Param("plan") String plan, @Param("updatedAt") long updatedAt);

    long advanceMessageRevision(@Param("sessionId") String sessionId, @Param("updatedAt") long updatedAt);

    long advanceActionRevision(@Param("sessionId") String sessionId, @Param("newTitle") String newTitle,
                               @Param("updatedAt") long updatedAt);

    int advanceSessionRevision(@Param("sessionId") String sessionId, @Param("expectedRevision") long expectedRevision);
}
