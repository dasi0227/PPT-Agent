package com.dasi.ppt.agent.domain.agent.service.interaction;

import com.dasi.ppt.agent.domain.agent.service.run.entity.RunInfo;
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

    public <A> A await(RunInfo runInfo, String toolCallId, Interaction<?, A> interaction) {
        // 1. 登记待答交互
        Future<?> task = Objects.requireNonNull(threadService.current(), "等待交互前必须绑定 Run 任务");
        InteractionKey interactionKey = new InteractionKey(runInfo.getId(), toolCallId);
        if (pendingInteraction.putIfAbsent(interactionKey, interaction) != null) {
            throw conflict(ErrorCode.INTERACTION_CLOSED);
        }

        // 2. 登记后复核任务，覆盖 cancelRun 先于登记的情况
        if (task.isCancelled()) {
            pendingInteraction.remove(interactionKey, interaction);
            throw new CancellationException();
        }

        SseEvent.InteractionChanged event = SseEvent.InteractionChanged.builder().runId(runInfo.getId()).build();
        try {
            // 3. 阻塞等待并通知
            eventPublisher.publish(runInfo.getSessionId(), event);
            return interaction.await();
        } finally {
            // 4. 退出时清理并再次通知
            pendingInteraction.remove(interactionKey, interaction);
            eventPublisher.publish(runInfo.getSessionId(), event);
        }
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
