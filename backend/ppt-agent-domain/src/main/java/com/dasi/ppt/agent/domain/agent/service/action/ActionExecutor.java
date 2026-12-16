package com.dasi.ppt.agent.domain.agent.service.action;

import com.dasi.ppt.agent.domain.agent.repository.IAgentRepository;
import com.dasi.ppt.agent.domain.agent.service.action.Action.ActionRequest;
import com.dasi.ppt.agent.domain.agent.service.action.Action.ActionResponse;
import com.dasi.ppt.agent.domain.agent.service.action.entity.ActionRecord;
import com.dasi.ppt.agent.domain.agent.service.action.enumeration.ActionStatus;
import com.dasi.ppt.agent.domain.agent.service.action.enumeration.ActionType;
import com.dasi.ppt.agent.domain.agent.service.action.impl.RenameAction;
import com.dasi.ppt.agent.domain.setting.model.entity.ModelConfigSettings;
import com.dasi.ppt.agent.domain.shared.entity.Plan;
import com.dasi.ppt.agent.domain.shared.entity.SessionMessage;
import com.dasi.ppt.agent.domain.shared.enumeration.ProjectChangeArea;
import com.dasi.ppt.agent.domain.shared.enumeration.SessionChangeArea;
import com.dasi.ppt.agent.domain.shared.event.Event;
import com.dasi.ppt.agent.domain.shared.event.EventPublisher;
import com.dasi.ppt.agent.domain.shared.event.impl.ActionChanged;
import com.dasi.ppt.agent.domain.shared.event.impl.ProjectChanged;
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

        // 2. 按操作类型还原请求，在事务外执行一次
        Action<ActionRequest, ActionResponse> action = (Action<ActionRequest, ActionResponse>) actions.get(actionType.getValue());
        ActionResponse candidate = null;
        try {
            threadService.checkCancelled();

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

            // 2.2 执行操作，取消和业务失败直接进入终态
            candidate = action.execute(actionRequest);
        } catch (CancellationException ex) {
            actionRecord.setActionStatus(ActionStatus.CANCELLED);
        } catch (AppException ex) {
            actionRecord.setActionStatus(ActionStatus.FAILED);
            actionRecord.setError(objectMapper.createObjectNode()
                    .put("code", ex.getErrorCode().getValue())
                    .put("message", ex.getMessage()));
        }

        // 3. 在同一事务中复核产物、保存终态并递增会话版本
        ActionResponse actionResponse = candidate;
        String newTitle = actionResponse instanceof RenameAction.Response rename && !rename.isKeep() ? rename.getTitle() : null;
        int revision = transactionTemplate.execute(transactionStatus -> {
            if (actionRecord.getActionStatus() == ActionStatus.RUNNING) {
                if (action.tryApply(actionContext, actionResponse)) {
                    actionRecord.setActionStatus(ActionStatus.COMPLETED);
                    actionRecord.setResult(objectMapper.valueToTree(actionResponse));
                } else {
                    actionRecord.setActionStatus(ActionStatus.CANCELLED);
                    actionRecord.setResult(null);
                }
            }

            return agentRepository.updateAction(actionRecord, ActionStatus.RUNNING,
                    actionRecord.getActionStatus() == ActionStatus.COMPLETED ? newTitle : null);
        });

        // 4. 提交后通知会话和操作变更，写回标题时刷新项目会话列表
        boolean completed = actionRecord.getActionStatus() == ActionStatus.COMPLETED;
        List<SessionChangeArea> areas = switch (actionType) {
            case RENAME, SUGGEST -> List.of(SessionChangeArea.STATE);
            default -> List.of(SessionChangeArea.STATE, SessionChangeArea.HISTORY);
        };
        eventPublisher.publishSession(sessionId, SessionChanged.event(revision, areas));
        eventPublisher.publishSession(sessionId, event);
        if (completed && newTitle != null) {
            eventPublisher.publishProject(actionRecord.getProjectId(), ProjectChanged.event(List.of(ProjectChangeArea.SESSIONS)));
        }

        // 5. 仅返回已成功提交的业务产物
        return ActionResult.builder()
                .actionStatus(actionRecord.getActionStatus())
                .actionResponse(completed ? actionResponse : null)
                .build();
    }
}
