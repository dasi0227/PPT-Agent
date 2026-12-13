package com.dasi.ppt.agent.domain.agent.service.action;

import com.dasi.ppt.agent.domain.agent.repository.IAgentRepository;
import com.dasi.ppt.agent.domain.agent.service.action.Action.ActionRequest;
import com.dasi.ppt.agent.domain.agent.service.action.Action.ActionResponse;
import com.dasi.ppt.agent.domain.agent.service.action.entity.ActionRecord;
import com.dasi.ppt.agent.domain.agent.service.action.enumeration.ActionStatus;
import com.dasi.ppt.agent.domain.agent.service.action.enumeration.ActionType;
import com.dasi.ppt.agent.domain.agent.service.action.impl.CommitAction;
import com.dasi.ppt.agent.domain.agent.service.action.impl.CompactAction;
import com.dasi.ppt.agent.domain.agent.service.action.impl.RenameAction;
import com.dasi.ppt.agent.domain.setting.model.entity.ModelConfigSettings;
import com.dasi.ppt.agent.domain.shared.enumeration.ErrorCode;
import com.dasi.ppt.agent.domain.shared.enumeration.ProjectChangeArea;
import com.dasi.ppt.agent.domain.shared.enumeration.SessionChangeArea;
import com.dasi.ppt.agent.domain.shared.exception.BusinessException;
import com.dasi.ppt.agent.domain.shared.exception.GatewayException;
import com.dasi.ppt.agent.domain.shared.service.NotifyService;
import com.dasi.ppt.agent.domain.shared.service.ThreadService;
import com.dasi.ppt.agent.domain.shared.sse.EventPublisher;
import com.dasi.ppt.agent.domain.shared.sse.SseEvent;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.RequiredArgsConstructor;
import org.springframework.core.GenericTypeResolver;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CancellationException;
import java.util.concurrent.Future;

import static com.dasi.ppt.agent.domain.shared.exception.BusinessException.conflict;
import static com.dasi.ppt.agent.domain.shared.exception.BusinessException.invalid;

@Service
@RequiredArgsConstructor
public class ActionExecutor {

    private final Map<String, Action<?>> actions;
    private final ObjectMapper objectMapper;
    private final IAgentRepository agentRepository;
    private final TransactionTemplate transaction;
    private final ThreadService threadService;
    private final EventPublisher eventPublisher;
    private final NotifyService notifyService;

    @Getter
    @Builder(toBuilder = true)
    @AllArgsConstructor
    @NoArgsConstructor
    public static class ActionContext {
        private String projectId;
        private ActionRecord actionRecord;
        private List<ModelConfigSettings> modelConfigs;
        // 受理时固定的写回依据，分别供改名和建议使用
        private String originalTitle;
        private String lastInstructionId;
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
        // 1. 取得已受理的操作记录和当前执行任务
        ActionRecord actionRecord = actionContext.getActionRecord();
        String actionId = actionRecord.getId();
        String sessionId = actionRecord.getSessionId();
        ActionType actionType = actionRecord.getActionType();
        Future<?> task = threadService.current();
        List<SessionChangeArea> areas = new ArrayList<>();
        areas.add(SessionChangeArea.ACTIONS);
        if (actionType != ActionType.RENAME && actionType != ActionType.SUGGEST) {
            areas.add(SessionChangeArea.HISTORY);
        }

        try {
            // 2. 仅允许从 PENDING 认领一次，调度期间已取消的任务直接结束
            boolean cancelledBeforeStart = task != null && task.isCancelled();
            ActionRecord started = actionRecord.toBuilder()
                    .actionStatus(cancelledBeforeStart ? ActionStatus.CANCELLED : ActionStatus.RUNNING)
                    .build();
            long startRevision = agentRepository.updateAction(started, ActionStatus.PENDING, null);

            // 3. 状态和会话版本提交后，通知客户端刷新操作及历史
            eventPublisher.publish(sessionId, SseEvent.SessionChanged.builder()
                    .revision(Long.toString(startRevision))
                    .areas(List.copyOf(areas))
                    .build());
            if (cancelledBeforeStart) {
                return ActionResult.builder().actionStatus(ActionStatus.CANCELLED).build();
            }

            // 4. 在事务外解析请求并执行操作
            ActionResponse response = null;
            ActionStatus executionStatus = ActionStatus.DONE;
            ErrorCode errorCode = null;
            String errorMessage = null;
            try {
                // 4.1 根据操作类型获取实现，解析对应的 Request 类型
                @SuppressWarnings("unchecked")
                Action<ActionRequest> action = (Action<ActionRequest>) actions.get(actionType.getValue());
                Class<?> requestType = GenericTypeResolver.resolveTypeArgument(action.getClass(), Action.class);

                // 4.2 转换业务输入，注入已认领的操作上下文
                ActionRequest request;
                try {
                    request = (ActionRequest) objectMapper.treeToValue(started.getInput(), requestType);
                } catch (JacksonException ex) {
                    throw invalid("操作参数格式无效：" + ex.getMessage());
                }
                request.setActionContext(actionContext.toBuilder().actionRecord(started).build());

                // 4.3 执行具体操作，返回的产物仍需通过写回校验
                response = action.execute(request);
            } catch (CancellationException ex) {
                executionStatus = ActionStatus.CANCELLED;
            } catch (BusinessException ex) {
                executionStatus = ActionStatus.FAILED;
                errorCode = ex.getErrorCode();
                errorMessage = ex.getMessage();
            } catch (GatewayException ex) {
                executionStatus = ActionStatus.FAILED;
                errorCode = ex.getErrorCode();
                errorMessage = ex.getMessage();
            }

            // 5. 在同一事务内复核写回依据、应用业务变更并保存终态
            ActionResponse actionResponse = response;
            ActionStatus initialStatus = executionStatus;
            JsonNode actionError = errorCode == null ? null : objectMapper.createObjectNode()
                    .put("code", errorCode.getValue())
                    .put("message", errorMessage);
            boolean preserveCommit = errorCode == ErrorCode.GIT_COMMIT_UNCERTAIN
                    || (response instanceof CommitAction.Response commit && commit.getHash() != null);
            ActionResult.ActionResultBuilder result = ActionResult.builder();
            long finishRevision = transaction.execute(transactionStatus -> {
                // 5.1 再次检查取消信号，不能用取消覆盖 Git 提交回执或结果未确认的错误
                ActionStatus currentStatus = agentRepository.findActionStatus(actionId);
                if (currentStatus != ActionStatus.RUNNING && currentStatus != ActionStatus.CANCELLING) {
                    throw conflict(ErrorCode.CONTENT_CONFLICT);
                }
                ActionStatus status = initialStatus;
                if (!preserveCommit && (currentStatus == ActionStatus.CANCELLING || (task != null && task.isCancelled()))) {
                    status = ActionStatus.CANCELLED;
                }

                // 5.2 改名不能覆盖用户后来修改的标题，建议必须仍对应最新指令和最后一次建议请求
                String newTitle = null;
                if (status == ActionStatus.DONE && actionResponse instanceof RenameAction.Response rename) {
                    String currentTitle = agentRepository.findSession(sessionId).getTitle();
                    if (!currentTitle.equals(actionContext.getOriginalTitle())) {
                        status = ActionStatus.CANCELLED;
                    } else if (!currentTitle.equals(rename.getTitle())) {
                        newTitle = rename.getTitle();
                    }
                } else if (status == ActionStatus.DONE && actionType == ActionType.SUGGEST) {
                    if (agentRepository.isLatestSuggestion(sessionId, actionId, actionContext.getLastInstructionId())) {
                        areas.add(SessionChangeArea.SUGGESTIONS);
                    } else {
                        status = ActionStatus.CANCELLED;
                    }
                }

                // 5.3 只保存有效产物。压缩正文写入摘要消息，操作结果只保留引用和统计
                JsonNode output = null;
                if (status == ActionStatus.DONE) {
                    if (actionResponse instanceof CompactAction.Response compact) {
                        String summaryId = agentRepository.compactContext(started, compact.getContent(), compact.getRetainedMessageIds());
                        output = objectMapper.createObjectNode()
                                .put("summary_id", summaryId)
                                .put("title", compact.getTitle())
                                .put("before_tokens", compact.getBeforeTokens())
                                .put("after_tokens", compact.getAfterTokens())
                                .put("max_tokens", compact.getMaxTokens());
                        areas.add(SessionChangeArea.CONTEXT);
                    } else if (actionResponse instanceof CommitAction.Response commit && commit.isEmpty()) {
                        output = objectMapper.createObjectNode().put("empty", true);
                    } else {
                        output = objectMapper.valueToTree(actionResponse);
                    }
                }

                // 5.4 只更新本次执行，取消时清空产物，失败时保留错误
                ActionRecord finished = started.toBuilder()
                        .actionStatus(status)
                        .result(output)
                        .error(status == ActionStatus.FAILED ? actionError : null)
                        .build();
                result.actionStatus(status).actionResponse(status == ActionStatus.DONE ? actionResponse : null);
                return agentRepository.updateAction(finished, currentStatus, newTitle);
            });

            // 6. 终态提交成功后，通知会话及发生改名的项目
            ActionResult actionResult = result.build();
            eventPublisher.publish(sessionId, SseEvent.SessionChanged.builder()
                    .revision(Long.toString(finishRevision))
                    .areas(areas)
                    .build());
            if (actionResult.getActionResponse() instanceof RenameAction.Response rename
                    && !rename.getTitle().equals(actionContext.getOriginalTitle())) {
                notifyService.notifyProjectChanged(actionContext.getProjectId(), ProjectChangeArea.SESSIONS);
            }
            return actionResult;
        } finally {
            // 7. 只清理独立调度的 Action 任务，保留同步调用方绑定的 Run 任务
            if (task != null && threadService.findTask(actionId) == task) {
                threadService.removeTask(actionId);
                threadService.clear();
            }
        }
    }
}
