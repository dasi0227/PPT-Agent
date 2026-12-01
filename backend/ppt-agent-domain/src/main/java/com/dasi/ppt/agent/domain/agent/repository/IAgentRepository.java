package com.dasi.ppt.agent.domain.agent.repository;

import com.dasi.ppt.agent.domain.agent.model.entity.ActionExecution;
import com.dasi.ppt.agent.domain.agent.model.entity.Checkpoint;
import com.dasi.ppt.agent.domain.agent.model.entity.Message;
import com.dasi.ppt.agent.domain.agent.model.entity.Run;
import com.dasi.ppt.agent.domain.agent.model.entity.Session;

import java.util.List;

public interface IAgentRepository {

    boolean exists(String sessionId);

    String findProjectId(String sessionId);

    Session findSession(String sessionId);

    List<Session> listProjectSessions(String projectId);

    void insertSession(Session session);

    void updateSessionTitle(String sessionId, String title, long updatedAt);

    int advanceSessionRevision(String sessionId, long expectedRevision);

    List<Message> listMessages(String sessionId);

    Run findRun(String runId);

    ActionExecution findAction(String actionId);

    List<Checkpoint> listCheckpoints(String sessionId);

    boolean hasReturnCheckpoint(String sessionId);

    void deleteReturnAndDetachedCheckpoints(String sessionId);
}
