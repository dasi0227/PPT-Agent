package com.dasi.ppt.agent.domain.agent.service.interaction;

import com.dasi.ppt.agent.domain.agent.service.run.entity.RunInfo;
import com.dasi.ppt.agent.domain.agent.service.run.entity.RunStat;
import com.dasi.ppt.agent.domain.agent.service.run.entity.RunState;
import com.dasi.ppt.agent.domain.agent.service.run.enumeration.RunStatus;
import com.dasi.ppt.agent.domain.agent.service.interaction.enumeration.InteractionType;
import com.dasi.ppt.agent.domain.shared.enumeration.ErrorCode;
import com.dasi.ppt.agent.domain.shared.event.Event;
import com.dasi.ppt.agent.domain.shared.event.EventPublisher;
import com.dasi.ppt.agent.domain.shared.event.impl.RunChanged;
import com.dasi.ppt.agent.domain.shared.service.ThreadService;
import com.dasi.ppt.agent.domain.shared.service.ThreadService.Task;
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

import static com.dasi.ppt.agent.domain.shared.exception.BusinessException.fail;
import static com.dasi.ppt.agent.domain.shared.exception.BusinessException.invalid;

@Service
@RequiredArgsConstructor
public class InteractionExecutor {

    private record InteractionKey(String runId, String toolCallId) {}

    private final EventPublisher eventPublisher;
    private final ObjectMapper objectMapper;
    private final ThreadService threadService;
    private final ConcurrentMap<InteractionKey, Interaction<?, ?>> pendingInteraction = new ConcurrentHashMap<>();

    /** 挂起当前运行并等待用户交互答复。 */
    public <A> A await(RunState runState, String toolCallId, Interaction<?, A> interaction) {
        // 1. 登记待答交互并检查 Run 是否仍在执行
        Task task = Objects.requireNonNull(threadService.current(), "等待交互前必须绑定 Run 任务");
        RunInfo runInfo = runState.getRunInfo();
        RunStat runStat = runState.getRunStat();
        InteractionKey interactionKey = new InteractionKey(runInfo.getId(), toolCallId);
        if (pendingInteraction.putIfAbsent(interactionKey, interaction) != null) {
            throw fail(ErrorCode.INTERACTION_CLOSED);
        }
        if (task.isCancelled() || runState.getRunStatus() != RunStatus.RUNNING) {
            pendingInteraction.remove(interactionKey, interaction);
            throw new CancellationException();
        }

        // 2. 暂停计时，通知客户端并等待答复
        long activeSince = runStat.getActiveSince();
        if (activeSince > 0) {
            long elapsed = Math.max(0L, System.currentTimeMillis() - activeSince);
            runStat.setActiveDuration(runStat.getActiveDuration() + elapsed);
            runStat.setActiveSince(0);
        }
        runState.setRunStatus(RunStatus.WAITING);
        Event<RunChanged> event = RunChanged.event(runInfo.getId());
        try {
            eventPublisher.publishSession(runInfo.getSessionId(), event);
            A answer = interaction.await();

            // 3. 答复与取消同时到达时，仅未取消的 Run 恢复执行和计时
            if (task.isCancelled() || runState.getRunStatus() != RunStatus.WAITING) {
                throw new CancellationException();
            }
            runStat.setActiveSince(System.currentTimeMillis());
            runState.setRunStatus(RunStatus.RUNNING);
            return answer;
        } catch (CancellationException ex) {
            if (runState.getRunStatus() == RunStatus.WAITING) {
                runState.setRunStatus(RunStatus.CANCELLING);
            }
            throw ex;
        } finally {
            // 4. 清理待答项后通知客户端
            pendingInteraction.remove(interactionKey, interaction);
            eventPublisher.publishSession(runInfo.getSessionId(), event);
        }
    }

    /** 取消指定运行的全部待答交互并唤醒等待线程。 */
    public void cancelRun(String runId) {
        pendingInteraction.forEach((key, interaction) -> {
            if (key.runId().equals(runId) && pendingInteraction.remove(key, interaction)) {
                interaction.cancel();
            }
        });
    }

    /** 提交用户答复并唤醒对应交互。 */
    public void answer(String runId, String toolCallId, InteractionType interactionType, JsonNode answerNode) {
        // 1. 查询待答交互
        InteractionKey interactionKey = new InteractionKey(runId, toolCallId);
        Interaction<?, Object> interaction = (Interaction<?, Object>) pendingInteraction.get(interactionKey);
        if (interaction == null) {
            throw fail(ErrorCode.INTERACTION_CLOSED);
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
            throw fail(ErrorCode.INTERACTION_CLOSED);
        }
        if (!interaction.complete(answer)) {
            throw fail(ErrorCode.INTERACTION_CLOSED);
        }
    }

    /** 获取指定工具调用的待答交互。 */
    public Interaction<?, ?> getPendingInteraction(String runId, String toolCallId) {
        Interaction<?, ?> interaction = pendingInteraction.get(new InteractionKey(runId, toolCallId));
        if (interaction == null) {
            throw fail(ErrorCode.INTERACTION_CLOSED);
        }
        return interaction;
    }

    /** 列出指定运行下待答交互的工具调用 ID。 */
    public List<String> listPending(String runId) {
        return pendingInteraction.keySet().stream()
                .filter(key -> key.runId().equals(runId))
                .map(InteractionKey::toolCallId)
                .toList();
    }
}
