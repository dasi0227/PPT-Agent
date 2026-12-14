package com.dasi.ppt.agent.domain.agent.service.tool.impl;

import com.dasi.ppt.agent.domain.agent.model.entity.Plan;
import com.dasi.ppt.agent.domain.agent.service.run.entity.RunInfo;
import com.dasi.ppt.agent.domain.agent.model.enumeration.StepStatus;
import com.dasi.ppt.agent.domain.agent.repository.IAgentRepository;
import com.dasi.ppt.agent.domain.agent.service.interaction.InteractionExecutor;
import com.dasi.ppt.agent.domain.agent.service.interaction.enumeration.InteractionDecision;
import com.dasi.ppt.agent.domain.agent.service.interaction.impl.PlanInteraction;
import com.dasi.ppt.agent.domain.agent.service.run.entity.RunState;
import com.dasi.ppt.agent.domain.agent.service.run.enumeration.RunMode;
import com.dasi.ppt.agent.domain.agent.service.tool.Tool;
import com.dasi.ppt.agent.domain.agent.service.tool.enumeration.ToolStatus;
import com.dasi.ppt.agent.domain.shared.event.Event;
import com.dasi.ppt.agent.domain.shared.event.EventPublisher;
import com.dasi.ppt.agent.domain.shared.event.SessionChangeArea;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.RequiredArgsConstructor;
import lombok.experimental.SuperBuilder;
import org.springframework.stereotype.Component;

import java.util.List;

@Component("create_plan")
@RequiredArgsConstructor
public class CreatePlan implements Tool<CreatePlan.Request> {

    private final InteractionExecutor interactionExecutor;
    private final IAgentRepository agentRepository;
    private final EventPublisher eventPublisher;

    @Getter
    @SuperBuilder
    @AllArgsConstructor
    @NoArgsConstructor
    public static class Request extends Tool.ToolRequest {
        private String content;
        private List<String> steps;
    }

    @Getter
    @SuperBuilder
    @AllArgsConstructor
    @NoArgsConstructor
    public static class Response extends Tool.ToolResponse {
        private Plan plan;
    }

    @Override
    public Response execute(Request request) {
        // 1. 解析上下文
        String toolCallId = request.getToolContext().getToolCall().id();
        RunState runState = request.getToolContext().getRunState();
        RunInfo runInfo = runState.getRunInfo();

        // 2. 构造计划审批表单，阻塞等待用户答复
        PlanInteraction.Form form = PlanInteraction.Form.builder()
                .content(request.getContent())
                .steps(request.getSteps())
                .build();
        PlanInteraction planInteraction = PlanInteraction.builder().form(form).build();
        PlanInteraction.Answer answer = interactionExecutor.await(runState, toolCallId, planInteraction);
        InteractionDecision interactionDecision = answer.getInteractionDecision();
        String feedback = answer.getFeedback();

        // 3. 用户拒绝时保留原计划与规划模式，直接返回受阻结果
        if (interactionDecision == InteractionDecision.REFUSE) {
            return Response.builder()
                    .toolStatus(ToolStatus.BLOCKED)
                    .interactionDecision(InteractionDecision.REFUSE)
                    .reason("用户拒绝了计划提案，请你根据 feedback 重新评估。")
                    .feedback(feedback)
                    .build();
        }

        // 4. 保存计划与模式，提交后更新运行状态
        List<Plan.PlanStep> planSteps = request.getSteps().stream()
                .map(title -> Plan.PlanStep.builder()
                        .title(title)
                        .stepStatus(StepStatus.PENDING)
                        .build())
                .toList();
        Plan plan = Plan.builder().steps(planSteps).build();

        long revision = agentRepository.approvePlan(runInfo, plan);
        runState.setRunMode(RunMode.CREATE);

        // 5. 推送计划变更通知并返回生效计划
        eventPublisher.publishSession(runInfo.getSessionId(), Event.SessionChanged.builder()
                .revision(Long.toString(revision))
                .areas(List.of(SessionChangeArea.PLAN))
                .build());
        return Response.builder()
                .toolStatus(ToolStatus.COMPLETED)
                .interactionDecision(interactionDecision)
                .feedback(feedback)
                .plan(plan)
                .build();
    }
}
