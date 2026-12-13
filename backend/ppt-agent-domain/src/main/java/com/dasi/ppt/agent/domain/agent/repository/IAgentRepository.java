package com.dasi.ppt.agent.domain.agent.repository;

import com.dasi.ppt.agent.domain.agent.model.entity.Checkpoint;
import com.dasi.ppt.agent.domain.agent.model.entity.SessionMessage;
import com.dasi.ppt.agent.domain.agent.model.entity.Plan;
import com.dasi.ppt.agent.domain.agent.service.action.entity.ActionRecord;
import com.dasi.ppt.agent.domain.agent.service.action.enumeration.ActionStatus;
import com.dasi.ppt.agent.domain.agent.service.run.entity.RunInfo;
import com.dasi.ppt.agent.domain.agent.service.run.entity.RunScope;
import com.dasi.ppt.agent.domain.agent.model.entity.Session;
import com.dasi.ppt.agent.domain.agent.model.enumeration.MessageType;

import java.util.List;

public interface IAgentRepository {

    boolean exists(String sessionId);

    Session findSession(String sessionId);

    List<Session> listProjectSessions(String projectId);

    void insertSession(Session session);

    void updateSessionTitle(String sessionId, String title, long updatedAt);

    long approvePlan(RunInfo runInfo, Plan plan);

    long updateSessionPlan(String sessionId, Plan plan);

    void updateRunScope(String runId, RunScope runScope);

    int advanceSessionRevision(String sessionId, long expectedRevision);

    List<SessionMessage> listMessages(String sessionId);

    List<SessionMessage> listRunMessages(String runId);

    Long appendToolMessage(RunInfo runInfo, String toolCallId, MessageType messageType, String contentJson);

    String findToolMessage(String runId, String toolCallId, MessageType messageType);

    String findLatestScreenshotId(String projectId, String slideId);

    RunInfo findRun(String runId);

    ActionRecord findAction(String actionId);

    ActionStatus findActionStatus(String actionId);

    long updateAction(ActionRecord actionRecord, ActionStatus expectedStatus, String newTitle);

    boolean isLatestSuggestion(String sessionId, String actionId, String lastInstructionId);

    String compactContext(ActionRecord actionRecord, String content, List<String> retainedMessageIds);

    List<Checkpoint> listCheckpoints(String sessionId);

    boolean hasReturnCheckpoint(String sessionId);

    void deleteReturnAndDetachedCheckpoints(String sessionId);
}
