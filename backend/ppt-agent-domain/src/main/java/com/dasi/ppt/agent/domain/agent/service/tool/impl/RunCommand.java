package com.dasi.ppt.agent.domain.agent.service.tool.impl;

import com.dasi.ppt.agent.domain.agent.model.entity.Run;
import com.dasi.ppt.agent.domain.agent.service.interaction.InteractionExecutor;
import com.dasi.ppt.agent.domain.agent.service.interaction.enumeration.InteractionDecision;
import com.dasi.ppt.agent.domain.agent.service.interaction.impl.PermissionInteraction;
import com.dasi.ppt.agent.domain.agent.service.run.RunState;
import com.dasi.ppt.agent.domain.agent.service.run.enumeration.RunStatus;
import com.dasi.ppt.agent.domain.agent.service.tool.Tool;
import com.dasi.ppt.agent.domain.agent.service.tool.enumeration.ToolError;
import com.dasi.ppt.agent.domain.agent.service.tool.enumeration.ToolStatus;
import com.dasi.ppt.agent.domain.gateway.IShellGateway;
import com.dasi.ppt.agent.domain.shared.exception.GatewayException;
import com.dasi.ppt.agent.domain.shared.service.PathService;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.RequiredArgsConstructor;
import lombok.experimental.SuperBuilder;
import org.springframework.stereotype.Component;

import java.util.concurrent.CancellationException;

@Component("run_command")
@RequiredArgsConstructor
public class RunCommand implements Tool<RunCommand.Request> {

    private final InteractionExecutor interactionExecutor;
    private final IShellGateway shellGateway;
    private final PathService pathService;

    @Getter
    @SuperBuilder
    @NoArgsConstructor
    public static class Request extends Tool.ToolRequest {
        private String command;
    }

    @Getter
    @SuperBuilder
    @NoArgsConstructor
    public static class Response extends Tool.ToolResponse {
        private Integer exitCode;
        private String stdout;
        private String stderr;
    }

    @Override
    public Response execute(Request request) {
        // 1. 读取执行上下文与命令原文
        String toolCallId = request.getToolContext().getToolCall().id();
        String projectId = request.getToolContext().getProjectId();
        RunState runState = request.getToolContext().getRunState();
        Run run = runState.getRun();
        String command = request.getCommand();

        // 2. 构造命令审批表单并阻塞等待用户答复
        PermissionInteraction.Form form = PermissionInteraction.Form.builder()
                .command(command)
                .build();
        PermissionInteraction permissionInteraction = PermissionInteraction.builder().form(form).build();
        PermissionInteraction.Answer answer = interactionExecutor.await(run, toolCallId, permissionInteraction);
        InteractionDecision interactionDecision = answer.getInteractionDecision();
        String feedback = answer.getFeedback();

        // 3. 用户拒绝时不执行命令，返回受阻结果与审批记录
        if (interactionDecision == InteractionDecision.REFUSE) {
            return Response.builder()
                    .toolStatus(ToolStatus.BLOCKED)
                    .interactionDecision(InteractionDecision.REFUSE)
                    .reason("用户拒绝执行该命令。")
                    .feedback(feedback)
                    .build();
        }

        // 4. 获批后复核取消状态
        if (run.getRunStatus() == RunStatus.CANCELLING || run.getRunStatus() == RunStatus.CANCELLED) {
            throw new CancellationException();
        }
        runState.getCancellationSignal().throwIfCancelled();

        // 5. 在项目目录执行一次 Shell 命令
        IShellGateway.ShellRequest shellRequest = IShellGateway.ShellRequest.builder()
                .path(pathService.projectDirectory(projectId))
                .command(command)
                .build();
        IShellGateway.ShellResult shellResult;
        try {
            shellResult = shellGateway.execute(shellRequest, runState.getCancellationSignal());
        } catch (GatewayException ex) {
            return Response.builder()
                    .toolStatus(ToolStatus.FAILED)
                    .toolError(ToolError.TOOL_EXECUTE_FAIL)
                    .interactionDecision(interactionDecision)
                    .feedback(feedback)
                    .reason(ex.getMessage())
                    .correction("命令执行失败，请根据 reason 调整命令或改用专用文稿工具后重试。")
                    .build();
        }

        // 6. 返回退出码、标准输出、标准错误与审批记录
        return Response.builder()
                .toolStatus(ToolStatus.COMPLETED)
                .interactionDecision(interactionDecision)
                .feedback(feedback)
                .exitCode(shellResult.getExitCode())
                .stdout(shellResult.getStdout())
                .stderr(shellResult.getStderr())
                .build();
    }
}
