package com.dasi.ppt.agent.domain.agent.service.tool.impl;

import com.dasi.ppt.agent.domain.agent.model.entity.Plan;
import com.dasi.ppt.agent.domain.agent.model.entity.Run;
import com.dasi.ppt.agent.domain.agent.repository.IAgentRepository;
import com.dasi.ppt.agent.domain.agent.service.run.RunState;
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

@Component("update_plan")
@RequiredArgsConstructor
public class UpdatePlan implements Tool<UpdatePlan.Request> {

    private final IAgentRepository agentRepository;
    private final NotifyService notifyService;

    @Getter
    @SuperBuilder
    @NoArgsConstructor
    public static class Request extends Tool.ToolRequest {
        private List<Plan.PlanStep> steps;
    }

    @Getter
    @SuperBuilder
    @NoArgsConstructor
    public static class Response extends Tool.ToolResponse {
        private Plan plan;
    }

    @Override
    public Response execute(Request request) {
        // 1. 解析上下文并组装目标计划
        RunState runState = request.getToolContext().getRunState();
        Run run = runState.getRun();
        Plan plan = request.getSteps() == null ? null : Plan.builder().steps(request.getSteps()).build();

        // 2. 在 RunState 锁内复核取消状态并更新会话计划与版本
        long revision;
        synchronized (runState) {
            if (run.getRunStatus() == RunStatus.CANCELLING || run.getRunStatus() == RunStatus.CANCELLED) {
                throw new CancellationException();
            }
            revision = agentRepository.updateSessionPlan(run.getSessionId(), plan);
        }

        // 3. 推送计划变更通知并返回生效结果
        notifyService.notifySessionChanged(run.getSessionId(), revision, SessionChangeArea.PLAN);
        return Response.builder()
                .toolStatus(ToolStatus.COMPLETED)
                .plan(plan)
                .build();
    }
}
