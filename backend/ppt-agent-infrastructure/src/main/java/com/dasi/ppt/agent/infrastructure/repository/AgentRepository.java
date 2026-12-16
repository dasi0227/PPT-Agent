package com.dasi.ppt.agent.infrastructure.repository;

import com.dasi.ppt.agent.domain.shared.entity.Appearance;
import com.dasi.ppt.agent.domain.shared.entity.Checkpoint;
import com.dasi.ppt.agent.domain.shared.entity.SessionMessage;
import com.dasi.ppt.agent.domain.shared.entity.Plan;
import com.dasi.ppt.agent.domain.agent.service.action.entity.ActionRecord;
import com.dasi.ppt.agent.domain.agent.service.action.enumeration.ActionStatus;
import com.dasi.ppt.agent.domain.agent.service.run.entity.RunInfo;
import com.dasi.ppt.agent.domain.agent.service.run.entity.RunScope;
import com.dasi.ppt.agent.domain.agent.service.run.entity.RunStat;
import com.dasi.ppt.agent.domain.agent.service.run.entity.RunState;
import com.dasi.ppt.agent.domain.shared.enumeration.MessageType;
import com.dasi.ppt.agent.domain.shared.enumeration.IntentDecision;
import com.dasi.ppt.agent.domain.agent.service.input.enumeration.InstructionStatus;
import com.dasi.ppt.agent.domain.agent.service.run.enumeration.RunMode;
import com.dasi.ppt.agent.domain.agent.repository.IAgentRepository;
import com.dasi.ppt.agent.domain.shared.enumeration.ErrorCode;
import com.dasi.ppt.agent.infrastructure.persistence.mapper.ActionMapper;
import com.dasi.ppt.agent.infrastructure.persistence.mapper.CheckpointMapper;
import com.dasi.ppt.agent.infrastructure.persistence.mapper.MessageMapper;
import com.dasi.ppt.agent.infrastructure.persistence.mapper.ProjectMapper;
import com.dasi.ppt.agent.infrastructure.persistence.mapper.RunMapper;
import com.dasi.ppt.agent.infrastructure.persistence.mapper.SessionMapper;
import com.dasi.ppt.agent.infrastructure.persistence.po.ActionPo;
import com.dasi.ppt.agent.infrastructure.persistence.po.MessagePo;
import com.dasi.ppt.agent.infrastructure.persistence.po.RunPo;
import lombok.RequiredArgsConstructor;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.part.MessagePart;
import org.springframework.ai.chat.messages.part.ReasoningPart;
import org.springframework.ai.chat.messages.part.TextPart;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.util.List;
import java.util.UUID;

import static com.dasi.ppt.agent.domain.shared.exception.BusinessException.fail;

@Repository
@RequiredArgsConstructor
public class AgentRepository implements IAgentRepository {

    private final SessionMapper sessionMapper;
    private final RunMapper runMapper;
    private final MessageMapper messageMapper;
    private final ProjectMapper projectMapper;
    private final ActionMapper actionMapper;
    private final CheckpointMapper checkpointMapper;
    private final ObjectMapper objectMapper;

    @Override
    @Transactional
    public int approvePlan(RunInfo runInfo, Plan plan) {
        long now = System.currentTimeMillis();
        String planJson = objectMapper.writeValueAsString(plan);
        runMapper.updateRunMode(runInfo.getId(), RunMode.CREATE.getValue(), now);
        return sessionMapper.updateSessionPlan(runInfo.getSessionId(), planJson, now);
    }

    @Override
    public String findSessionTitle(String sessionId) {
        return sessionMapper.findSessionTitle(sessionId);
    }

    @Override
    public void updateSessionTitle(String sessionId, String title) {
        sessionMapper.updateSessionTitleForAction(sessionId, title);
    }

    @Override
    public int updateSessionPlan(String sessionId, Plan plan) {
        String planJson = plan == null ? null : objectMapper.writeValueAsString(plan);
        return sessionMapper.updateSessionPlan(sessionId, planJson, System.currentTimeMillis());
    }

    @Override
    public void updateRunScope(String runId, RunScope runScope) {
        String scopeJson = objectMapper.writeValueAsString(runScope.getSlideIds());
        runMapper.updateRunScope(runId, scopeJson, System.currentTimeMillis());
    }

    @Override
    public int advanceSessionRevision(String sessionId, int expectedRevision) {
        return sessionMapper.advanceSessionRevision(sessionId, expectedRevision);
    }

    @Override
    public List<SessionMessage> listMessages(String sessionId) {
        return messageMapper.listMessages(sessionId).stream().map(this::toEntity).toList();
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
    public int appendAssistantMessage(RunInfo runInfo, String messageId, AssistantMessage assistantMessage) {
        // 1. 单独保存可展示的思考内容，原生消息只回放一次
        for (ReasoningPart reasoningPart : assistantMessage.getReasoning()) {
            String thinking = reasoningPart.text() == null ? reasoningPart.summary() : reasoningPart.text();
            if (thinking != null && !thinking.isBlank()) {
                messageMapper.insertMessage(newMessage(runInfo, UUID.randomUUID().toString(), MessageType.THINKING)
                        .content(objectMapper.writeValueAsString(thinking))
                        .build());
            }
        }

        // 2. 纯文本直接存正文，其余输出保留原生分段、调用顺序和协议载荷
        List<MessagePart> parts = assistantMessage.getParts();
        boolean plainText = parts.size() == 1 && parts.get(0) instanceof TextPart textPart
                && textPart.payload() == null && textPart.attributes().isEmpty();
        MessagePo messagePo = newMessage(runInfo, messageId, MessageType.ASSISTANT)
                .content(objectMapper.writeValueAsString(assistantMessage.getText() == null ? "" : assistantMessage.getText()))
                .raw(plainText ? null : objectMapper.writeValueAsString(parts.toArray(MessagePart[]::new)))
                .build();
        messageMapper.insertMessage(messagePo);
        return sessionMapper.advanceRevisionAndUpdateTime(runInfo.getSessionId(), messagePo.getCreatedAt());
    }

    @Override
    @Transactional
    public int appendRuntimeMessage(RunInfo runInfo, String instruction) {
        MessagePo messagePo = newMessage(runInfo, UUID.randomUUID().toString(), MessageType.RUNTIME)
                .content(objectMapper.writeValueAsString(instruction))
                .build();
        messageMapper.insertMessage(messagePo);
        return sessionMapper.advanceRevisionAndUpdateTime(runInfo.getSessionId(), messagePo.getCreatedAt());
    }

    @Override
    @Transactional
    public int appendToolMessage(RunInfo runInfo, String toolCallId, MessageType messageType, String contentJson) {
        MessagePo messagePo = newMessage(runInfo, UUID.randomUUID().toString(), messageType)
                .toolCallId(toolCallId)
                .content(contentJson)
                .build();
        messageMapper.insertMessage(messagePo);
        return sessionMapper.advanceRevisionAndUpdateTime(runInfo.getSessionId(), messagePo.getCreatedAt());
    }

    private MessagePo.MessagePoBuilder newMessage(RunInfo runInfo, String messageId, MessageType messageType) {
        return MessagePo.builder()
                .id(messageId)
                .sessionId(runInfo.getSessionId())
                .runId(runInfo.getId())
                .messageType(messageType.getValue())
                .createdAt(System.currentTimeMillis());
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
    public Appearance findRenderAppearance(String projectId) {
        return AppearanceConverter.toEntity(projectMapper.findRenderAppearance(projectId));
    }

    @Override
    public RunInfo findRun(String runId) {
        RunPo runPo = runMapper.findRun(runId);
        if (runPo == null) {
            throw fail(ErrorCode.RUN_NOT_FOUND);
        }
        JsonNode error = runPo.getError() == null ? null : objectMapper.readTree(runPo.getError());
        return RunInfo.builder()
                .id(runPo.getId())
                .projectId(runPo.getProjectId())
                .sessionId(runPo.getSessionId())
                .responseMessageId(runPo.getResponseMessageId())
                .errorCode(error == null ? null : error.required("code").asString())
                .errorMessage(error == null ? null : error.required("message").asString())
                .createdAt(runPo.getCreatedAt())
                .updatedAt(runPo.getUpdatedAt())
                .build();
    }

    @Override
    @Transactional
    public int completeRun(RunState runState, String responseMessageId) {
        // 1. 在同一次更新中固定最终回复、净修改和运行用量
        RunInfo runInfo = runState.getRunInfo();
        RunStat runStat = runState.getRunStat();
        long now = System.currentTimeMillis();
        long elapsed = runStat.getActiveSince() == 0 ? 0 : Math.max(0, now - runStat.getActiveSince());
        RunPo runPo = RunPo.builder()
                .id(runInfo.getId())
                .sessionId(runInfo.getSessionId())
                .responseMessageId(responseMessageId)
                .changes(objectMapper.writeValueAsString(runState.getFileChanges().values()))
                .inputTokens(runStat.getInputTokens())
                .outputTokens(runStat.getOutputTokens())
                .totalTokens(runStat.getTotalTokens())
                .callCount(runStat.getCallCount())
                .activeDuration(runStat.getActiveDuration() + elapsed)
                .updatedAt(now)
                .build();
        if (runMapper.completeRun(runPo) == 0) {
            throw fail(ErrorCode.CONTENT_CONFLICT);
        }

        // 2. 将终态与会话版本一同提交
        return sessionMapper.advanceRevisionAndUpdateTime(runInfo.getSessionId(), now);
    }

    @Override
    public ActionRecord findAction(String actionId) {
        throw new UnsupportedOperationException();
    }

    @Override
    public ActionStatus findActionStatus(String actionId) {
        String status = actionMapper.findStatus(actionId);
        if (status == null) {
            throw fail(ErrorCode.ACTION_NOT_FOUND);
        }
        return ActionStatus.fromValue(status);
    }

    @Override
    @Transactional
    public int updateAction(ActionRecord actionRecord, ActionStatus expectedStatus) {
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
            throw fail(ErrorCode.CONTENT_CONFLICT);
        }

        // 2. 业务写回与操作终态共用一次会话版本递增
        return sessionMapper.advanceRevisionAndUpdateTime(actionRecord.getSessionId(), System.currentTimeMillis());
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

    private SessionMessage toEntity(MessagePo messagePo) {
        return SessionMessage.builder()
                .id(messagePo.getId())
                .sessionId(messagePo.getSessionId())
                .runId(messagePo.getRunId())
                .seq(messagePo.getSeq())
                .messageType(MessageType.fromValue(messagePo.getMessageType()))
                .finalResponse(messagePo.isFinalResponse())
                .content(objectMapper.readTree(messagePo.getContent()))
                .raw(messagePo.getRaw() == null ? null : objectMapper.readTree(messagePo.getRaw()))
                .toolCallId(messagePo.getToolCallId())
                .intentDecision(messagePo.getInstructionDecision() == null ? null : IntentDecision.fromValue(messagePo.getInstructionDecision()))
                .instructionStatus(messagePo.getInstructionStatus() == null ? null : InstructionStatus.fromValue(messagePo.getInstructionStatus()))
                .contextPosition(messagePo.getContextPosition())
                .createdAt(messagePo.getCreatedAt())
                .build();
    }
}
