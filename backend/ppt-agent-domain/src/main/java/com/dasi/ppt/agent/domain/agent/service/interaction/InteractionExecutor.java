package com.dasi.ppt.agent.domain.agent.service.interaction;

import com.dasi.ppt.agent.domain.agent.service.run.entity.RunInfo;
import com.dasi.ppt.agent.domain.agent.service.run.entity.RunStat;
import com.dasi.ppt.agent.domain.agent.service.run.entity.RunState;
import com.dasi.ppt.agent.domain.agent.service.run.enumeration.RunStatus;
import com.dasi.ppt.agent.domain.agent.service.interaction.enumeration.InteractionType;
import com.dasi.ppt.agent.domain.shared.enumeration.ErrorCode;
import com.dasi.ppt.agent.domain.shared.service.ThreadService;
import com.dasi.ppt.agent.domain.shared.sse.EventPublisher;
import com.dasi.ppt.agent.domain.shared.sse.SseEvent;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.util.List;
import java.util.Objects;
import java.util.concurrent.CancellationException;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import java.util.concurrent.Future;

import static com.dasi.ppt.agent.domain.shared.exception.BusinessException.conflict;
import static com.dasi.ppt.agent.domain.shared.exception.BusinessException.invalid;

@Service
@RequiredArgsConstructor
public class InteractionExecutor {

    private record InteractionKey(String runId, String toolCallId) {}

    private final EventPublisher eventPublisher;
    private final ObjectMapper objectMapper;
    private final ThreadService threadService;
    private final ConcurrentMap<InteractionKey, Interaction<?, ?>> pendingInteraction = new ConcurrentHashMap<>();

    public <A> A await(RunState runState, String toolCallId, Interaction<?, A> interaction) {
        // 1. 登记待答交互，首个等待结算当前计时段
        Future<?> task = Objects.requireNonNull(threadService.current(), "等待交互前必须绑定 Run 任务");
        RunInfo runInfo = runState.getRunInfo();
        RunStat runStat = runState.getRunStat();
        InteractionKey interactionKey = new InteractionKey(runInfo.getId(), toolCallId);
        synchronized (runState) {
            if (pendingInteraction.putIfAbsent(interactionKey, interaction) != null) {
                throw conflict(ErrorCode.INTERACTION_CLOSED);
            }
            RunStatus status = runState.getRunStatus();
            if (task.isCancelled() || (status != RunStatus.RUNNING && status != RunStatus.WAITING)) {
                pendingInteraction.remove(interactionKey, interaction);
                throw new CancellationException();
            }
            if (status == RunStatus.RUNNING) {
                long activeSince = runStat.getActiveSince();
                if (activeSince > 0) {
                    long elapsed = Math.max(0L, System.currentTimeMillis() - activeSince);
                    runStat.setActiveDuration(runStat.getActiveDuration() + elapsed);
                    runStat.setActiveSince(0);
                }
                runState.setRunStatus(RunStatus.WAITING);
            }
        }

        // 2. 在锁外通知并等待答复
        SseEvent.InteractionChanged event = SseEvent.InteractionChanged.builder().runId(runInfo.getId()).build();
        A answer;
        boolean runCancelled;
        try {
            eventPublisher.publish(runInfo.getSessionId(), event);
            answer = interaction.await();
        } finally {
            // 3. 最后一个待答交互退出时恢复计时，取消交由 Run 收尾
            synchronized (runState) {
                pendingInteraction.remove(interactionKey, interaction);
                RunStatus status = runState.getRunStatus();
                runCancelled = task.isCancelled() || (status != RunStatus.WAITING && status != RunStatus.RUNNING);
                if (status == RunStatus.WAITING && !runCancelled && !interaction.getFuture().isCancelled() && listPending(runInfo.getId()).isEmpty()) {
                    runStat.setActiveSince(System.currentTimeMillis());
                    runState.setRunStatus(RunStatus.RUNNING);
                }
            }
            eventPublisher.publish(runInfo.getSessionId(), event);
        }
        if (runCancelled) {
            throw new CancellationException();
        }
        return answer;
    }

    public void answer(String runId, String toolCallId, InteractionType interactionType, JsonNode answerNode) {
        // 1. 查询待答交互
        InteractionKey interactionKey = new InteractionKey(runId, toolCallId);
        Interaction<?, Object> interaction = (Interaction<?, Object>) pendingInteraction.get(interactionKey);
        if (interaction == null) {
            throw conflict(ErrorCode.INTERACTION_CLOSED);
        }

        // 2. 检查交互类型是否一致
        if (interaction.getInteractionType() != interactionType) {
            throw invalid("交互类型不匹配：" + interaction.getInteractionType().getValue());
        }

        // 3. 解析答复对象
        if (answerNode == null || !answerNode.isObject()) {
            throw invalid("交互答复必须为 JSON 对象");
        }
        Object answer;
        try {
            answer = objectMapper.treeToValue(answerNode, interaction.getAnswerType());
        } catch (JacksonException ex) {
            throw invalid("交互答复格式无效：" + ex.getMessage());
        }

        // 4. 校验答复内容
        interaction.validate(answer);

        // 5. 原子认领并唤醒
        if (!pendingInteraction.remove(interactionKey, interaction)) {
            throw conflict(ErrorCode.INTERACTION_CLOSED);
        }
        if (!interaction.complete(answer)) {
            throw conflict(ErrorCode.INTERACTION_CLOSED);
        }
    }

    public Interaction<?, ?> getPendingInteraction(String runId, String toolCallId) {
        Interaction<?, ?> interaction = pendingInteraction.get(new InteractionKey(runId, toolCallId));
        if (interaction == null) {
            throw conflict(ErrorCode.INTERACTION_CLOSED);
        }
        return interaction;
    }

    public List<String> listPending(String runId) {
        return pendingInteraction.keySet().stream()
                .filter(key -> key.runId().equals(runId))
                .map(InteractionKey::toolCallId)
                .toList();
    }

    public void cancelRun(String runId) {
        pendingInteraction.forEach((key, interaction) -> {
            if (key.runId().equals(runId) && pendingInteraction.remove(key, interaction)) {
                interaction.cancel();
            }
        });
    }
}
