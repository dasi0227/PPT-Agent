package com.dasi.ppt.agent.domain.agent.service.action.impl;

import com.dasi.ppt.agent.domain.agent.service.action.Action;
import com.dasi.ppt.agent.domain.agent.service.action.ActionExecutor.ActionContext;
import com.dasi.ppt.agent.domain.agent.service.action.ActionModel;
import com.dasi.ppt.agent.domain.agent.service.prompt.impl.CommitPrompt;
import com.dasi.ppt.agent.domain.shared.gateway.IGitGateway;
import com.dasi.ppt.agent.domain.shared.service.LockService;
import com.dasi.ppt.agent.domain.shared.service.PathService;
import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.RequiredArgsConstructor;
import lombok.experimental.SuperBuilder;
import org.springframework.stereotype.Component;

import java.nio.file.Path;
import java.util.List;

import static com.dasi.ppt.agent.domain.shared.exception.BusinessException.invalid;

@Component("commit")
@RequiredArgsConstructor
public class CommitAction implements Action<CommitAction.Request> {

    private final PathService pathService;
    private final LockService lockService;
    private final CommitPrompt commitPrompt;
    private final ActionModel actionModel;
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
    @JsonInclude(JsonInclude.Include.NON_NULL)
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

    @Override
    public Response execute(Request request) {
        // 1. 暂存项目文稿，没有差异时直接返回，不调用模型
        ActionContext context = request.getActionContext();
        Path repoDir = pathService.projectDirectory(context.getProjectId());
        Object projectLock = lockService.projectLock(context.getProjectId());
        IGitGateway.StageResult changes;
        synchronized (projectLock) {
            context.checkCancelled();
            changes = gitGateway.stage(IGitGateway.StageRequest.builder().repoDir(repoDir).build());
        }
        if (changes.getFiles().isEmpty()) {
            return Response.builder().empty(true).build();
        }

        // 2. 在锁外生成提交说明，纠错仅限于模型产物
        CommitPrompt.Input input = CommitPrompt.Input.builder()
                .changes(changes)
                .build();
        Response response = actionModel.call(context, commitPrompt.assemble(input), commitPrompt.getToolDefinitions(), arguments -> {
            String title = ActionModel.title(arguments);
            String summary = title.substring(title.indexOf(':') + 1);
            if (summary.isBlank() || !summary.equals(" " + summary.stripLeading())) {
                throw invalid("提交标题须在类型和冒号后用一个空格分隔非空摘要。");
            }
            return Response.builder()
                    .title(title)
                    .items(ActionModel.lines(arguments, "items"))
                    .build();
        });

        // 3. 只提交模型分析过的暂存快照，提交结果不确定时不重试
        String message = response.getTitle();
        if (!response.getItems().isEmpty()) {
            message += "\n\n- " + String.join("\n- ", response.getItems());
        }
        IGitGateway.CommitRequest commitRequest = IGitGateway.CommitRequest.builder()
                .repoDir(repoDir)
                .stagedSnapshot(changes.getStagedSnapshot())
                .message(message)
                .build();
        IGitGateway.CommitResult commit;
        synchronized (projectLock) {
            context.checkCancelled();
            commit = gitGateway.commit(commitRequest);
        }

        // 4. 回执以 Git 为准，二进制文件只计入文件数
        int insertions = 0;
        int deletions = 0;
        for (IGitGateway.FileChange file : changes.getFiles()) {
            if (file.getInsertions() != null) {
                insertions += file.getInsertions();
                deletions += file.getDeletions();
            }
        }
        response.hash = commit.getHash();
        response.branch = commit.getBranch();
        response.committedAt = commit.getCommittedAt();
        response.filesChanged = changes.getFiles().size();
        response.insertions = insertions;
        response.deletions = deletions;
        return response;
    }
}
