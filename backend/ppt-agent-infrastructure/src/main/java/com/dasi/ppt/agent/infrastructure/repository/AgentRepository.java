package com.dasi.ppt.agent.infrastructure.repository;

import com.dasi.ppt.agent.domain.agent.model.entity.ActionExecution;
import com.dasi.ppt.agent.domain.agent.model.entity.Checkpoint;
import com.dasi.ppt.agent.domain.agent.model.entity.SessionMessage;
import com.dasi.ppt.agent.domain.agent.model.entity.Plan;
import com.dasi.ppt.agent.domain.agent.service.run.entity.RunInfo;
import com.dasi.ppt.agent.domain.agent.service.run.entity.RunScope;
import com.dasi.ppt.agent.domain.agent.model.entity.Session;
import com.dasi.ppt.agent.domain.agent.model.enumeration.MessageType;
import com.dasi.ppt.agent.domain.agent.service.run.enumeration.RunMode;
import com.dasi.ppt.agent.domain.agent.service.run.enumeration.RunStatus;
import com.dasi.ppt.agent.domain.agent.repository.IAgentRepository;
import com.dasi.ppt.agent.infrastructure.persistence.mapper.CheckpointMapper;
import com.dasi.ppt.agent.infrastructure.persistence.mapper.MessageMapper;
import com.dasi.ppt.agent.infrastructure.persistence.mapper.RunMapper;
import com.dasi.ppt.agent.infrastructure.persistence.mapper.SessionMapper;
import com.dasi.ppt.agent.infrastructure.persistence.po.MessagePo;
import com.dasi.ppt.agent.infrastructure.persistence.po.SessionPo;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;

import java.util.List;
import java.util.UUID;

@Repository
@RequiredArgsConstructor
public class AgentRepository implements IAgentRepository {

    private final SessionMapper sessionMapper;
    private final RunMapper runMapper;
    private final MessageMapper messageMapper;
    private final CheckpointMapper checkpointMapper;
    private final ObjectMapper objectMapper;

    @Override
    public boolean exists(String sessionId) {
        return sessionMapper.exists(sessionId);
    }

    @Override
    public String findProjectId(String sessionId) {
        return sessionMapper.findProjectId(sessionId);
    }

    @Override
    public Session findSession(String sessionId) {
        return toEntity(sessionMapper.findSession(sessionId));
    }

    @Override
    public List<Session> listProjectSessions(String projectId) {
        return sessionMapper.listProjectSessions(projectId)
                .stream()
                .map(this::toEntity)
                .toList();
    }

    @Override
    public void insertSession(Session session) {
        sessionMapper.insertSession(toPo(session));
    }

    @Override
    public void updateSessionTitle(String sessionId, String title, long updatedAt) {
        sessionMapper.updateSessionTitle(sessionId, title, updatedAt);
    }

    @Override
    @Transactional
    public long approvePlan(RunInfo runInfo, Plan plan) {
        long now = System.currentTimeMillis();
        String planJson = objectMapper.writeValueAsString(plan);
        runMapper.updateRunMode(runInfo.getId(), RunMode.CREATE.getValue(), now);
        return sessionMapper.updateSessionPlan(runInfo.getSessionId(), planJson, now);
    }

    @Override
    public long updateSessionPlan(String sessionId, Plan plan) {
        String planJson = plan == null ? null : objectMapper.writeValueAsString(plan);
        return sessionMapper.updateSessionPlan(sessionId, planJson, System.currentTimeMillis());
    }

    @Override
    public void updateRunScope(String runId, RunScope runScope) {
        String scopeJson = objectMapper.writeValueAsString(runScope.getSlideIds());
        runMapper.updateRunScope(runId, scopeJson, System.currentTimeMillis());
    }

    @Override
    public int advanceSessionRevision(String sessionId, long expectedRevision) {
        return sessionMapper.advanceSessionRevision(sessionId, expectedRevision);
    }

    @Override
    public List<SessionMessage> listMessages(String sessionId) {
        throw new UnsupportedOperationException();
    }

    @Override
    @Transactional
    public Long appendToolMessage(RunInfo runInfo, String toolCallId, MessageType messageType, String contentJson) {
        MessagePo messagePo = MessagePo.builder()
                .id(UUID.randomUUID().toString())
                .sessionId(runInfo.getSessionId())
                .runId(runInfo.getId())
                .toolCallId(toolCallId)
                .messageType(messageType.getValue())
                .content(contentJson)
                .createdAt(System.currentTimeMillis())
                .build();
        messageMapper.insertToolMessage(messagePo);
        return sessionMapper.advanceMessageRevision(runInfo.getSessionId(), messagePo.getCreatedAt());
    }

    @Override
    public String findToolMessage(String runId, String toolCallId, MessageType messageType) {
        return messageMapper.findToolContent(runId, toolCallId, messageType.getValue());
    }

    @Override
    public String findLatestScreenshotId(String projectId, String slideId) {
        return messageMapper.findLatestScreenshotId(projectId, slideId);
    }

    @Override
    public RunInfo findRun(String runId) {
        throw new UnsupportedOperationException();
    }

    @Override
    public ActionExecution findAction(String actionId) {
        throw new UnsupportedOperationException();
    }

    @Override
    public List<Checkpoint> listCheckpoints(String sessionId) {
        throw new UnsupportedOperationException();
    }

    @Override
    public boolean hasReturnCheckpoint(String sessionId) {
        return checkpointMapper.hasReturnCheckpoint(sessionId);
    }

    @Override
    public void deleteReturnAndDetachedCheckpoints(String sessionId) {
        checkpointMapper.deleteReturnAndDetachedCheckpoints(sessionId);
    }

    private static SessionPo toPo(Session session) {
        return SessionPo.builder()
                .id(session.getId())
                .projectId(session.getProjectId())
                .title(session.getTitle())
                .updatedAt(session.getUpdatedAt())
                .build();
    }

    private Session toEntity(SessionPo sessionPo) {
        if (sessionPo == null) return null;
        return Session.builder()
                .id(sessionPo.getId())
                .projectId(sessionPo.getProjectId())
                .revision(sessionPo.getRevision())
                .plan(sessionPo.getPlan() == null ? null : objectMapper.readValue(sessionPo.getPlan(), Plan.class))
                .title(sessionPo.getTitle())
                .updatedAt(sessionPo.getUpdatedAt())
                .runStatus(sessionPo.getRunStatus() == null ? null : RunStatus.fromValue(sessionPo.getRunStatus()))
                .hasActiveActions(sessionPo.isHasActiveActions())
                .build();
    }
}
