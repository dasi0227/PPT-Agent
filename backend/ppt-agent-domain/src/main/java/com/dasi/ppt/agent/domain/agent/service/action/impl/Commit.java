package com.dasi.ppt.agent.domain.agent.service.action.impl;

import com.dasi.ppt.agent.domain.agent.service.action.Action;
import com.dasi.ppt.agent.domain.agent.service.action.ActionExecutor.ActionContext;
import com.dasi.ppt.agent.domain.agent.service.prompt.impl.CommitPrompt;
import com.dasi.ppt.agent.domain.shared.gateway.IGitGateway;
import com.dasi.ppt.agent.domain.shared.gateway.ILlmGateway;
import com.dasi.ppt.agent.domain.shared.service.LockService;
import com.dasi.ppt.agent.domain.shared.service.PathService;
import com.networknt.schema.Error;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.RequiredArgsConstructor;
import lombok.experimental.SuperBuilder;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.stereotype.Component;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.nio.file.Path;
import java.util.List;

import static com.dasi.ppt.agent.domain.shared.exception.BusinessException.invalid;

@Component("commit")
@RequiredArgsConstructor
public class Commit implements Action<Commit.Request, Commit.Response> {

    private final PathService pathService;
    private final LockService lockService;
    private final CommitPrompt commitPrompt;
    private final ObjectMapper objectMapper;
    private final ILlmGateway llmGateway;
    private final IGitGateway gitGateway;

    @Getter
    @SuperBuilder
    @NoArgsConstructor
    public static class Request extends ActionRequest {
    }

    @Getter
    @SuperBuilder
    @AllArgsConstructor
    @NoArgsConstructor
    public static class Response extends ActionResponse {
        private boolean empty;
        private String title;
        private List<String> items;
        private String hash;
        private String branch;
        private Integer filesChanged;
        private Integer insertions;
        private Integer deletions;
        private Long committedAt;
    }

    @Getter
    @SuperBuilder
    @AllArgsConstructor
    @NoArgsConstructor
    public static class Output extends ActionOutput {
        private String title;
        private List<String> items;
    }

    @Override
    public Response execute(Request request) {
        // 1. 暂存项目文稿，没有差异时直接返回空回执
        ActionContext actionContext = request.getActionContext();
        String projectId = actionContext.getActionRecord().getProjectId();
        Path repoDir = pathService.projectDirectory(projectId);
        IGitGateway.StageRequest stageRequest = IGitGateway.StageRequest.builder().repoDir(repoDir).build();
        IGitGateway.StageResult stageResult = lockService.withProjectLock(projectId, () -> gitGateway.stage(stageRequest));
        if (stageResult.getFiles().isEmpty()) {
            return Response.builder().empty(true).build();
        }

        // 2. 在项目锁外根据暂存差异生成提交说明
        CommitPrompt.Input commitInput = CommitPrompt.Input.builder()
                .changes(stageResult)
                .build();
        ILlmGateway.LlmRequest llmRequest = ILlmGateway.LlmRequest.builder()
                .messages(commitPrompt.assemble(commitInput))
                .toolDefinitions(List.of())
                .modelConfigs(actionContext.getModelConfigs())
                .build();
        AssistantMessage assistantMessage = llmGateway.call(llmRequest).getAssistantMessage();

        // 3.1 只接受一份完整的 JSON 正文
        if (assistantMessage.hasToolCalls() || !assistantMessage.getMedia().isEmpty()) {
            throw invalid("提交说明只允许返回 JSON 正文。");
        }
        JsonNode outputNode;
        try {
            outputNode = objectMapper.readTree(assistantMessage.getText());
        } catch (JacksonException ex) {
            throw invalid("提交说明必须是单个完整的 JSON 对象，不能包含额外文本。");
        }

        // 3.2 使用请求携带的输出 Schema 校验提交说明
        List<Error> errors = request.getOutputSchema().validate(outputNode);
        if (!errors.isEmpty()) {
            throw invalid(errors.get(0).toString());
        }
        Output output = objectMapper.treeToValue(outputNode, Output.class);

        // 3.3 去除标题和明细的首尾空白，保留明细原顺序
        String title = output.getTitle().strip();
        List<String> items = output.getItems().stream()
                .map(String::strip)
                .toList();

        // 4. 由 Git 网关复核并提交模型分析过的暂存快照
        String message = items.isEmpty() ? title : title + "\n\n- " + String.join("\n- ", items);
        IGitGateway.CommitRequest commitRequest = IGitGateway.CommitRequest.builder()
                .repoDir(repoDir)
                .stagedSnapshot(stageResult.getStagedSnapshot())
                .message(message)
                .build();
        IGitGateway.CommitResult commitResult = lockService.withProjectLock(projectId, () -> gitGateway.commit(commitRequest));

        // 5. 回执以 Git 为准，二进制文件只计入文件数
        int insertions = 0;
        int deletions = 0;
        for (IGitGateway.FileChange fileChange : stageResult.getFiles()) {
            if (fileChange.getInsertions() != null) {
                insertions += fileChange.getInsertions();
                deletions += fileChange.getDeletions();
            }
        }
        return Response.builder()
                .title(title)
                .items(List.copyOf(items))
                .hash(commitResult.getHash())
                .branch(commitResult.getBranch())
                .committedAt(commitResult.getCommittedAt())
                .filesChanged(stageResult.getFiles().size())
                .insertions(insertions)
                .deletions(deletions)
                .build();
    }

    @Override
    public boolean tryApply(ActionContext actionContext, Response response) {
        return true;
    }
}
