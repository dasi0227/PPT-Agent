package com.dasi.ppt.agent.domain.agent.service.action;

import com.dasi.ppt.agent.domain.agent.model.entity.Plan;
import com.dasi.ppt.agent.domain.agent.model.entity.SessionMessage;
import com.dasi.ppt.agent.domain.agent.repository.IAgentRepository;
import com.dasi.ppt.agent.domain.agent.service.action.Action.ActionRequest;
import com.dasi.ppt.agent.domain.agent.service.action.Action.ActionResponse;
import com.dasi.ppt.agent.domain.agent.service.action.entity.ActionRecord;
import com.dasi.ppt.agent.domain.agent.service.action.enumeration.ActionStatus;
import com.dasi.ppt.agent.domain.agent.service.action.enumeration.ActionType;
import com.dasi.ppt.agent.domain.agent.service.action.impl.CommitAction;
import com.dasi.ppt.agent.domain.agent.service.action.impl.RenameAction;
import com.dasi.ppt.agent.domain.project.repository.IProjectRepository;
import com.dasi.ppt.agent.domain.setting.model.entity.ModelConfigSettings;
import com.dasi.ppt.agent.domain.shared.enumeration.ErrorCode;
import com.dasi.ppt.agent.domain.shared.enumeration.ProjectChangeArea;
import com.dasi.ppt.agent.domain.shared.enumeration.SessionChangeArea;
import com.dasi.ppt.agent.domain.shared.event.Event;
import com.dasi.ppt.agent.domain.shared.event.EventPublisher;
import com.dasi.ppt.agent.domain.shared.event.impl.ActionChanged;
import com.dasi.ppt.agent.domain.shared.event.impl.ProjectChanged;
import com.dasi.ppt.agent.domain.shared.event.impl.SessionChanged;
import com.dasi.ppt.agent.domain.shared.exception.BusinessException;
import com.dasi.ppt.agent.domain.shared.exception.GatewayException;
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
import java.util.concurrent.Future;

import static com.dasi.ppt.agent.domain.shared.exception.BusinessException.fail;
import static com.dasi.ppt.agent.domain.shared.exception.BusinessException.invalid;

@Service
@RequiredArgsConstructor
public class ActionExecutor {

    private final Map<String, Action<?>> actions;
    private final ObjectMapper objectMapper;
    private final IAgentRepository agentRepository;
    private final IProjectRepository projectRepository;
    private final TransactionTemplate transaction;
    private final EventPublisher eventPublisher;

    @Getter
    @Builder
    @AllArgsConstructor
    @NoArgsConstructor
    public static class ActionContext {
        private String projectId;
        private ActionRecord actionRecord;
        private List<ModelConfigSettings> modelConfigs;
        private Future<?> task;

        // 受理时固定当前分支的历史、计划和写回依据
        private List<SessionMessage> history;
        private Plan currentPlan;
        private String originalTitle;
        private SessionMessage instruction;

        // 仅修订时提供同组最近的成功记录，润色还需要首次提交的原稿
        private ActionRecord lastSuccess;
        private String originalDraft;

        public String getLastInstructionId() {
            return instruction == null ? null : instruction.getId();
        }

        public String revisionContent(String baseActionId, String feedback) {
            if (baseActionId == null && feedback == null) {
                return null;
            }
            if (baseActionId == null || baseActionId.isBlank() || feedback == null || feedback.isBlank()) {
                throw invalid("修订时必须同时提供有效的 base_action_id 和 feedback");
            }
            if (lastSuccess == null || !baseActionId.equals(lastSuccess.getId())
                    || !actionRecord.getOperationId().equals(lastSuccess.getOperationId())
                    || !actionRecord.getSessionId().equals(lastSuccess.getSessionId())
                    || actionRecord.getActionType() != lastSuccess.getActionType()
                    || lastSuccess.getActionStatus() != ActionStatus.DONE) {
                throw fail(ErrorCode.STALE_BASE);
            }
            return lastSuccess.getResult().required("content").asString();
        }

        public boolean isCancelled() {
            return task != null && task.isCancelled();
        }

        public void checkCancelled() {
            if (isCancelled()) {
                throw new CancellationException();
            }
        }
    }

    @Getter
    @Builder
    @AllArgsConstructor
    @NoArgsConstructor
    public static class ActionResult {
        private ActionStatus actionStatus;
        private ActionResponse actionResponse;
    }

    public ActionResult execute(ActionContext actionContext) {
        // 1. 按操作类型取得实现和对应的 Request 类型
        ActionRecord actionRecord = actionContext.getActionRecord();
        String sessionId = actionRecord.getSessionId();
        ActionType actionType = actionRecord.getActionType();
        @SuppressWarnings("unchecked")
        Action<ActionRequest> action = (Action<ActionRequest>) actions.get(actionType.getValue());
        Class<?> requestType = GenericTypeResolver.resolveTypeArgument(action.getClass(), Action.class);

        // 2. 通知操作开始，在写入事务之外执行模型和 Git 调用
        Event<ActionChanged> event = ActionChanged.event(actionRecord.getId());
        eventPublisher.publishSession(sessionId, event);

        ActionResponse response = null;
        try {
            actionContext.checkCancelled();
            ActionRequest request;
            try {
                request = (ActionRequest) objectMapper.treeToValue(actionRecord.getInput(), requestType);
            } catch (JacksonException ex) {
                throw invalid("操作参数格式无效：" + ex.getMessage());
            }
            request.setActionContext(actionContext);
            response = action.execute(request);
            actionRecord.setActionStatus(ActionStatus.DONE);
            actionRecord.setResult(objectMapper.valueToTree(response));
        } catch (CancellationException ex) {
            actionRecord.setActionStatus(ActionStatus.CANCELLED);
        } catch (BusinessException | GatewayException ex) {
            ErrorCode code = ex instanceof BusinessException business
                    ? business.getErrorCode() : ((GatewayException) ex).getErrorCode();
            actionRecord.setActionStatus(ActionStatus.FAILED);
            actionRecord.setError(objectMapper.createObjectNode()
                    .put("code", code.getValue())
                    .put("message", ex.getMessage()));
        }

        // 3. 同事务复核写回依据、保存产物和终态、推进会话版本。已确认的 Git 提交不再响应取消
        boolean committed = response instanceof CommitAction.Response commit && !commit.isEmpty();
        String newTitle = response instanceof RenameAction.Response rename && !rename.isKeep() ? rename.getTitle() : null;
        int revision = transaction.execute(status -> {
            if (actionRecord.getActionStatus() == ActionStatus.DONE) {
                boolean stale = switch (actionType) {
                    case RENAME -> !actionContext.getOriginalTitle().equals(projectRepository.findSession(sessionId).getTitle());
                    case SUGGEST -> !agentRepository.isLatestSuggestion(sessionId, actionRecord.getId(), actionContext.getLastInstructionId());
                    default -> false;
                };
                if (stale || (!committed && actionContext.isCancelled())) {
                    actionRecord.setActionStatus(ActionStatus.CANCELLED);
                    actionRecord.setResult(null);
                }
            }
            return agentRepository.updateAction(actionRecord, ActionStatus.RUNNING,
                    actionRecord.getActionStatus() == ActionStatus.DONE ? newTitle : null);
        });

        // 4. 提交后通知受影响的区域，写回标题时刷新项目会话列表
        boolean done = actionRecord.getActionStatus() == ActionStatus.DONE;
        List<SessionChangeArea> areas = switch (actionType) {
            case RENAME, SUGGEST -> List.of(SessionChangeArea.STATE);
            default -> List.of(SessionChangeArea.STATE, SessionChangeArea.HISTORY);
        };
        eventPublisher.publishSession(sessionId, SessionChanged.event(revision, areas));
        eventPublisher.publishSession(sessionId, event);
        if (done && newTitle != null) {
            eventPublisher.publishProject(actionContext.getProjectId(), ProjectChanged.event(List.of(ProjectChangeArea.SESSIONS)));
        }
        return ActionResult.builder()
                .actionStatus(actionRecord.getActionStatus())
                .actionResponse(done ? response : null)
                .build();
    }
}
