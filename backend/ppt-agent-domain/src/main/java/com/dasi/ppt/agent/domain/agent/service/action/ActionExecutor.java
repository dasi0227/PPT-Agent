package com.dasi.ppt.agent.domain.agent.service.action;

import com.dasi.ppt.agent.domain.agent.repository.IAgentRepository;
import com.dasi.ppt.agent.domain.agent.service.action.Action.ActionRequest;
import com.dasi.ppt.agent.domain.agent.service.action.Action.ActionResponse;
import com.dasi.ppt.agent.domain.agent.service.action.entity.ActionRecord;
import com.dasi.ppt.agent.domain.agent.service.action.enumeration.ActionStatus;
import com.dasi.ppt.agent.domain.setting.model.entity.ModelConfigSettings;
import com.dasi.ppt.agent.domain.shared.enumeration.ErrorCode;
import com.dasi.ppt.agent.domain.shared.exception.BusinessException;
import com.dasi.ppt.agent.domain.shared.exception.GatewayException;
import com.dasi.ppt.agent.domain.shared.service.NotifyService;
import com.dasi.ppt.agent.domain.shared.sse.SessionChangeArea;
import lombok.*;
import org.springframework.core.GenericTypeResolver;
import org.springframework.stereotype.Service;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;

import java.util.List;
import java.util.Map;

import static com.dasi.ppt.agent.domain.shared.exception.BusinessException.invalid;

@Service
@RequiredArgsConstructor
public class ActionExecutor {

    private final Map<String, Action<?>> actions;
    private final ObjectMapper objectMapper;
    private final IAgentRepository agentRepository;
    private final NotifyService notifyService;

    @Data
    @Builder
    @AllArgsConstructor
    @NoArgsConstructor
    public static class ActionContext {
        private String projectId;
        private ActionRecord actionRecord;
        private List<ModelConfigSettings> modelConfigs;
        private String originalTitle;
        private String lastInstructionId;
    }

    @Data
    @Builder
    @AllArgsConstructor
    @NoArgsConstructor
    public static class ActionResult {
        private ActionStatus actionStatus;
        private ActionResponse actionResponse;
    }

    public ActionResult execute(ActionContext actionContext) {
        // 1. 根据操作类型取得实现和对应的 Request 类型
        ActionRecord actionRecord = actionContext.getActionRecord();
        Action<ActionRequest> action = (Action<ActionRequest>) actions.get(actionRecord.getActionType().getValue());
        Class<?> requestType = GenericTypeResolver.resolveTypeArgument(action.getClass(), Action.class);

        // 2. 解析业务输入，注入上下文并执行操作
        ActionResult actionResult = ActionResult.builder().build();
        ErrorCode errorCode = null;
        String errorMessage = null;
        try {
            ActionRequest request;
            try {
                request = (ActionRequest) objectMapper.treeToValue(actionRecord.getInput(), requestType);
            } catch (JacksonException ex) {
                throw invalid("操作参数格式无效：" + ex.getMessage());
            }
            request.setActionContext(actionContext);
            actionResult.setActionResponse(action.execute(request));
        } catch (BusinessException ex) {
            errorCode = ex.getErrorCode();
            errorMessage = ex.getMessage();
        } catch (GatewayException ex) {
            errorCode = ex.getErrorCode();
            errorMessage = ex.getMessage();
        }

        // 3. 成功时保存业务产物，失败时保存错误码和错误信息
        if (errorCode == null) {
            actionResult.setActionStatus(ActionStatus.DONE);
            actionRecord.setResult(objectMapper.valueToTree(actionResult.getActionResponse()));
        } else {
            actionResult.setActionStatus(ActionStatus.FAILED);
            actionRecord.setError(objectMapper.createObjectNode()
                    .put("code", errorCode.getValue())
                    .put("message", errorMessage));
        }

        // 4. 在仓储事务中保存终态并递增会话版本，提交后通知客户端刷新操作
        actionRecord.setActionStatus(actionResult.getActionStatus());
        long revision = agentRepository.updateAction(actionRecord, ActionStatus.RUNNING, null);
        notifyService.notifySessionChanged(actionRecord.getSessionId(), revision, SessionChangeArea.ACTIONS);
        return actionResult;
    }
}
