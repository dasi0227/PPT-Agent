package com.dasi.ppt.agent.domain.agent.service.action;

import com.dasi.ppt.agent.domain.agent.repository.IAgentRepository;
import com.dasi.ppt.agent.domain.agent.service.action.Action.ActionRequest;
import com.dasi.ppt.agent.domain.agent.service.action.Action.ActionResponse;
import com.dasi.ppt.agent.domain.agent.service.action.entity.ActionRecord;
import com.dasi.ppt.agent.domain.agent.service.action.enumeration.ActionStatus;
import com.dasi.ppt.agent.domain.agent.service.action.enumeration.ActionType;
import com.dasi.ppt.agent.domain.setting.model.entity.ModelConfigSettings;
import com.dasi.ppt.agent.domain.shared.entity.Plan;
import com.dasi.ppt.agent.domain.shared.entity.SessionMessage;
import com.dasi.ppt.agent.domain.shared.event.Event;
import com.dasi.ppt.agent.domain.shared.event.EventPublisher;
import com.dasi.ppt.agent.domain.shared.event.impl.ActionChanged;
import com.dasi.ppt.agent.domain.shared.event.impl.SessionChanged;
import com.dasi.ppt.agent.domain.shared.exception.AppException;
import com.dasi.ppt.agent.domain.shared.service.ThreadService;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.RequiredArgsConstructor;
import org.springframework.core.GenericTypeResolver;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;

import java.util.List;
import java.util.Map;
import java.util.concurrent.CancellationException;

import static com.dasi.ppt.agent.domain.shared.exception.BusinessException.invalid;

@Service
@RequiredArgsConstructor
public class ActionExecutor {

    private final Map<String, Action<?, ?>> actions;
    private final ActionRegistry actionRegistry;
    private final ThreadService threadService;
    private final ObjectMapper objectMapper;
    private final IAgentRepository agentRepository;
    private final TransactionTemplate transactionTemplate;
    private final EventPublisher eventPublisher;

    @Getter
    @Builder
    @AllArgsConstructor
    @NoArgsConstructor
    public static class ActionContext {
        // 受理时固定的会话材料
        private ActionRecord actionRecord;
        private List<ModelConfigSettings> modelConfigs;
        private List<SessionMessage> history;
        private Plan plan;

        // 命名和建议的写回复核依据
        private String originalTitle;
        private String lastInstructionId;

        // 首次原稿和上次草稿
        private String originalDraft;
        private String previousDraft;
    }

    @Getter
    @Builder
    @AllArgsConstructor
    @NoArgsConstructor
    public static class ActionResult {
        private ActionStatus actionStatus;
        private ActionResponse actionResponse;
    }

    /** 执行已受理的操作并返回提交后的结果。 */
    public ActionResult execute(ActionContext actionContext) {
        // 1. 通知会话开始执行本次操作
        ActionRecord actionRecord = actionContext.getActionRecord();
        String actionId = actionRecord.getId();
        String sessionId = actionRecord.getSessionId();
        ActionType actionType = actionRecord.getActionType();
        Event<ActionChanged> event = ActionChanged.event(actionId);
        eventPublisher.publishSession(sessionId, event);

        // 2. 检查取消，按操作类型还原请求并在事务外执行一次
        int revision;
        ActionResponse actionResponse = null;
        try {
            threadService.checkCancelled();
            Action<ActionRequest, ActionResponse> action = (Action<ActionRequest, ActionResponse>) actions.get(actionType.getValue());

            // 2.1 从记录中读取业务输入，再注入执行上下文和输出 Schema
            Class<?>[] types = GenericTypeResolver.resolveTypeArguments(action.getClass(), Action.class);
            ActionRequest actionRequest;
            try {
                actionRequest = objectMapper.treeToValue(actionRecord.getInput(), types[0].asSubclass(ActionRequest.class));
            } catch (JacksonException ex) {
                throw invalid("操作参数格式无效：" + ex.getMessage());
            }
            actionRequest.setActionContext(actionContext);
            actionRequest.setOutputSchema(actionRegistry.getOutputSchema(actionType));

            // 2.2 生成候选产物
            ActionResponse candidate = action.execute(actionRequest);

            // 3. 同事务应用产物、提交终态并递增会话版本，复核未通过时回滚
            revision = transactionTemplate.execute(transactionStatus -> {
                if (!action.tryApply(actionContext, candidate)) {
                    throw new CancellationException();
                }
                actionRecord.setResult(objectMapper.valueToTree(candidate));
                actionRecord.setActionStatus(ActionStatus.COMPLETED);
                return agentRepository.updateAction(actionRecord, ActionStatus.RUNNING);
            });
            actionResponse = candidate;
        } catch (CancellationException | AppException ex) {
            // 4.1 终态写入冲突直接上抛，避免再次提交
            if (actionRecord.getActionStatus() != ActionStatus.RUNNING) {
                throw ex;
            }

            // 4.2 执行或复核失败时，在业务事务之外单独提交终态
            if (ex instanceof AppException appException) {
                actionRecord.setActionStatus(ActionStatus.FAILED);
                actionRecord.setError(objectMapper.createObjectNode()
                        .put("code", appException.getErrorCode().getValue())
                        .put("message", appException.getMessage()));
            } else {
                actionRecord.setActionStatus(ActionStatus.CANCELLED);
            }
            revision = agentRepository.updateAction(actionRecord, ActionStatus.RUNNING);
        }

        // 5. 终态提交后通知会话和操作变更，仅返回已提交的产物
        eventPublisher.publishSession(sessionId, SessionChanged.event(revision, actionType.getSessionChangeAreas()));
        eventPublisher.publishSession(sessionId, event);
        return ActionResult.builder()
                .actionStatus(actionRecord.getActionStatus())
                .actionResponse(actionResponse)
                .build();
    }
}
