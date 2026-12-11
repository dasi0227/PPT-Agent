package com.dasi.ppt.agent.domain.agent.service.tool.impl;

import com.dasi.ppt.agent.domain.agent.model.entity.Plan;
import com.dasi.ppt.agent.domain.agent.model.entity.Run;
import com.dasi.ppt.agent.domain.agent.model.enumeration.PlanStepStatus;
import com.dasi.ppt.agent.domain.agent.repository.IAgentRepository;
import com.dasi.ppt.agent.domain.agent.service.interaction.InteractionExecutor;
import com.dasi.ppt.agent.domain.agent.service.interaction.enumeration.InteractionDecision;
import com.dasi.ppt.agent.domain.agent.service.interaction.impl.PlanInteraction;
import com.dasi.ppt.agent.domain.agent.service.run.RunState;
import com.dasi.ppt.agent.domain.agent.service.run.enumeration.RunMode;
import com.dasi.ppt.agent.domain.agent.service.run.enumeration.RunStatus;
import com.dasi.ppt.agent.domain.agent.service.tool.Tool;
import com.dasi.ppt.agent.domain.agent.service.tool.enumeration.ToolStatus;
import com.dasi.ppt.agent.domain.shared.service.NotifyService;
import com.dasi.ppt.agent.domain.shared.enumeration.SessionChangeArea;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.RequiredArgsConstructor;
import lombok.experimental.SuperBuilder;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.concurrent.CancellationException;

@Component("create_plan")
@RequiredArgsConstructor
public class CreatePlan implements Tool<CreatePlan.Request> {

    private final InteractionExecutor interactionExecutor;
    private final IAgentRepository agentRepository;
    private final NotifyService notifyService;

    @Getter
    @SuperBuilder
    @NoArgsConstructor
    public static class Request extends Tool.ToolRequest {
        private String content;
        private List<String> steps;
    }

    @Getter
    @SuperBuilder
    @NoArgsConstructor
    public static class Response extends Tool.ToolResponse {
        private Plan plan;
    }

    @Override
    public Response execute(Request request) {
        // 1. 解析上下文
        String toolCallId = request.getToolContext().getToolCall().id();
        RunState runState = request.getToolContext().getRunState();
        Run run = runState.getRun();

        // 2. 构造计划审批表单，阻塞等待用户答复
        PlanInteraction.Form form = PlanInteraction.Form.builder()
                .content(request.getContent())
                .steps(request.getSteps())
                .build();
        PlanInteraction planInteraction = PlanInteraction.builder().form(form).build();
        PlanInteraction.Answer answer = interactionExecutor.await(run, toolCallId, planInteraction);
        InteractionDecision interactionDecision = answer.getInteractionDecision();
        String feedback = answer.getFeedback();

        // 2. 用户拒绝时保留原计划与规划模式，直接返回受阻结果
        if (interactionDecision == InteractionDecision.REFUSE) {
            return Response.builder()
                    .toolStatus(ToolStatus.BLOCKED)
                    .interactionDecision(InteractionDecision.REFUSE)
                    .reason("用户拒绝了计划提案，请你根据 feedback 重新评估。")
                    .feedback(feedback)
                    .build();
        }

        // 3. 组装生效计划，并在 RunState 锁内复核取消状态后原子提交计划与模式切换
        List<Plan.PlanStep> planSteps = request.getSteps().stream()
                .map(title -> Plan.PlanStep.builder()
                        .title(title)
                        .planStepStatus(PlanStepStatus.PENDING)
                        .build())
                .toList();
        Plan plan = Plan.builder().steps(planSteps).build();

        long revision;
        synchronized (runState) {
            if (run.getRunStatus() == RunStatus.CANCELLING || run.getRunStatus() == RunStatus.CANCELLED) {
                throw new CancellationException();
            }
            revision = agentRepository.approvePlan(run, plan);
            run.setRunMode(RunMode.CREATE);
        }

        // 4. 推送计划变更通知并返回生效计划
        notifyService.notifySessionChanged(run.getSessionId(), revision, SessionChangeArea.PLAN);
        return Response.builder()
                .toolStatus(ToolStatus.COMPLETED)
                .interactionDecision(interactionDecision)
                .feedback(feedback)
                .plan(plan)
                .build();
    }
}
