package com.dasi.ppt.agent.infrastructure.repository;

import com.dasi.ppt.agent.domain.agent.model.entity.Checkpoint;
import com.dasi.ppt.agent.domain.agent.model.entity.SessionMessage;
import com.dasi.ppt.agent.domain.agent.model.entity.Plan;
import com.dasi.ppt.agent.domain.agent.service.action.entity.ActionRecord;
import com.dasi.ppt.agent.domain.agent.service.action.enumeration.ActionStatus;
import com.dasi.ppt.agent.domain.agent.service.run.entity.RunInfo;
import com.dasi.ppt.agent.domain.agent.service.run.entity.RunScope;
import com.dasi.ppt.agent.domain.agent.model.entity.Session;
import com.dasi.ppt.agent.domain.agent.model.enumeration.MessageType;
import com.dasi.ppt.agent.domain.agent.service.input.enumeration.InstructionDecision;
import com.dasi.ppt.agent.domain.agent.service.input.enumeration.InstructionStatus;
import com.dasi.ppt.agent.domain.agent.service.run.enumeration.RunMode;
import com.dasi.ppt.agent.domain.agent.service.run.enumeration.RunStatus;
import com.dasi.ppt.agent.domain.agent.repository.IAgentRepository;
import com.dasi.ppt.agent.domain.shared.enumeration.ErrorCode;
import com.dasi.ppt.agent.infrastructure.persistence.mapper.ActionMapper;
import com.dasi.ppt.agent.infrastructure.persistence.mapper.CheckpointMapper;
import com.dasi.ppt.agent.infrastructure.persistence.mapper.MessageMapper;
import com.dasi.ppt.agent.infrastructure.persistence.mapper.RunMapper;
import com.dasi.ppt.agent.infrastructure.persistence.mapper.SessionMapper;
import com.dasi.ppt.agent.infrastructure.persistence.po.ActionPo;
import com.dasi.ppt.agent.infrastructure.persistence.po.MessagePo;
import com.dasi.ppt.agent.infrastructure.persistence.po.SessionPo;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;

import java.util.List;
import java.util.UUID;

import static com.dasi.ppt.agent.domain.shared.exception.BusinessException.conflict;
import static com.dasi.ppt.agent.domain.shared.exception.BusinessException.notFound;

@Repository
@RequiredArgsConstructor
public class AgentRepository implements IAgentRepository {

    private final SessionMapper sessionMapper;
    private final RunMapper runMapper;
    private final MessageMapper messageMapper;
    private final ActionMapper actionMapper;
    private final CheckpointMapper checkpointMapper;
    private final ObjectMapper objectMapper;

    @Override
    public boolean exists(String sessionId) {
        return sessionMapper.exists(sessionId);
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
    public List<SessionMessage> listRunMessages(String runId) {
        return messageMapper.listRunMessages(runId)
                .stream()
                .map(this::toEntity)
                .toList();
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
    public ActionRecord findAction(String actionId) {
        throw new UnsupportedOperationException();
    }

    @Override
    public ActionStatus findActionStatus(String actionId) {
        String status = actionMapper.findStatus(actionId);
        if (status == null) {
            throw notFound(ErrorCode.ACTION_NOT_FOUND);
        }
        return ActionStatus.fromValue(status);
    }

    @Override
    @Transactional
    public long updateAction(ActionRecord actionRecord, ActionStatus expectedStatus, String newTitle) {
        // 1. 仅更新运行中的操作，避免覆盖已保存的终态
        ActionPo actionPo = ActionPo.builder()
                .id(actionRecord.getId())
                .sessionId(actionRecord.getSessionId())
                .actionType(actionRecord.getActionType().getValue())
                .actionStatus(actionRecord.getActionStatus().getValue())
                .result(actionRecord.getResult() == null ? null : actionRecord.getResult().toString())
                .error(actionRecord.getError() == null ? null : actionRecord.getError().toString())
                .build();
        if (actionMapper.updateAction(actionPo, expectedStatus.getValue()) == 0) {
            throw conflict(ErrorCode.CONTENT_CONFLICT, "操作状态已变化，无法重复提交");
        }

        // 2. 改名和操作状态共用一次会话版本递增
        return sessionMapper.advanceActionRevision(actionRecord.getSessionId(), newTitle, System.currentTimeMillis());
    }

    @Override
    public boolean isLatestSuggestion(String sessionId, String actionId, String lastInstructionId) {
        return actionMapper.isLatestSuggestion(sessionId, actionId, lastInstructionId);
    }

    @Override
    @Transactional
    public String compactContext(ActionRecord actionRecord, String content, List<String> retainedMessageIds) {
        // 1. 只移出本次已压缩的消息，保留历史正文和受理后追加的上下文
        String sessionId = actionRecord.getSessionId();
        messageMapper.removeCompressedContext(sessionId, actionRecord.getSeq(), objectMapper.writeValueAsString(retainedMessageIds));

        // 2. 摘要排在保留消息之前，历史顺序仍按新消息追加
        MessagePo summary = MessagePo.builder()
                .id(UUID.randomUUID().toString())
                .sessionId(sessionId)
                .runId(actionRecord.getRunId())
                .content(objectMapper.writeValueAsString(content))
                .createdAt(System.currentTimeMillis())
                .build();
        messageMapper.insertSummary(summary);
        return summary.getId();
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

    private SessionMessage toEntity(MessagePo messagePo) {
        return SessionMessage.builder()
                .id(messagePo.getId())
                .sessionId(messagePo.getSessionId())
                .runId(messagePo.getRunId())
                .seq(messagePo.getSeq())
                .messageType(MessageType.fromValue(messagePo.getMessageType()))
                .content(objectMapper.readTree(messagePo.getContent()))
                .raw(messagePo.getRaw() == null ? null : objectMapper.readTree(messagePo.getRaw()))
                .toolCallId(messagePo.getToolCallId())
                .instructionDecision(messagePo.getInstructionDecision() == null ? null : InstructionDecision.fromValue(messagePo.getInstructionDecision()))
                .instructionStatus(messagePo.getInstructionStatus() == null ? null : InstructionStatus.fromValue(messagePo.getInstructionStatus()))
                .contextPosition(messagePo.getContextPosition())
                .createdAt(messagePo.getCreatedAt())
                .build();
    }
}
