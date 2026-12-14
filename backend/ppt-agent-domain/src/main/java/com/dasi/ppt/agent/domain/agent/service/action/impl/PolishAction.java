package com.dasi.ppt.agent.domain.agent.service.action.impl;

import com.dasi.ppt.agent.domain.agent.service.action.Action;
import com.dasi.ppt.agent.domain.agent.service.action.ActionExecutor.ActionContext;
import com.dasi.ppt.agent.domain.agent.service.action.ActionModel;
import com.dasi.ppt.agent.domain.agent.service.prompt.impl.PolishPrompt;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.RequiredArgsConstructor;
import lombok.experimental.SuperBuilder;
import org.springframework.stereotype.Component;

import static com.dasi.ppt.agent.domain.shared.exception.BusinessException.invalid;

@Component("polish")
@RequiredArgsConstructor
public class PolishAction implements Action<PolishAction.Request> {

    private final PolishPrompt polishPrompt;
    private final ActionModel actionModel;

    @Getter
    @SuperBuilder
    @AllArgsConstructor
    @NoArgsConstructor
    public static class Request extends ActionRequest {
        private String text;
        private String baseActionId;
        private String feedback;
    }

    @Getter
    @SuperBuilder
    @AllArgsConstructor
    @NoArgsConstructor
    public static class Response extends ActionResponse {
        private String title;
        private String content;
        private boolean changed;
    }

    @Override
    public Response execute(Request request) {
        // 1. 首次润色使用请求原文，修订沿用首次原文及最近成功的全文
        ActionContext context = request.getActionContext();
        String lastRevision = context.revisionContent(request.getBaseActionId(), request.getFeedback());
        if (lastRevision != null && request.getText() != null) {
            throw invalid("润色修订不能重新提交 text");
        }
        String userDraft = lastRevision == null ? request.getText() : context.getOriginalDraft();
        if (userDraft == null || userDraft.isBlank()) {
            throw invalid("润色原文不能为空");
        }

        // 2. 组装原稿、上一版和本轮反馈
        PolishPrompt.Input input = PolishPrompt.Input.builder()
                .userDraft(userDraft)
                .lastRevision(lastRevision)
                .revisionFeedback(request.getFeedback())
                .build();

        // 3. 保留正文原有空白，始终与首次原文比较
        return actionModel.call(context, polishPrompt.assemble(input), polishPrompt.getToolDefinitions(), arguments -> {
            String content = ActionModel.content(arguments);
            return Response.builder()
                    .title(ActionModel.title(arguments))
                    .content(content)
                    .changed(!userDraft.equals(content))
                    .build();
        });
    }
}
