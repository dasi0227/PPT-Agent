package com.dasi.ppt.agent.domain.agent.service.tool.impl;

import com.dasi.ppt.agent.domain.agent.model.entity.Plan;
import com.dasi.ppt.agent.domain.agent.service.run.entity.RunInfo;
import com.dasi.ppt.agent.domain.agent.repository.IAgentRepository;
import com.dasi.ppt.agent.domain.agent.service.run.entity.RunState;
import com.dasi.ppt.agent.domain.agent.service.tool.Tool;
import com.dasi.ppt.agent.domain.agent.service.tool.enumeration.ToolStatus;
import com.dasi.ppt.agent.domain.shared.service.NotifyService;
import com.dasi.ppt.agent.domain.shared.enumeration.SessionChangeArea;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.RequiredArgsConstructor;
import lombok.experimental.SuperBuilder;
import org.springframework.stereotype.Component;

import java.util.List;

@Component("update_plan")
@RequiredArgsConstructor
public class UpdatePlan implements Tool<UpdatePlan.Request> {

    private final IAgentRepository agentRepository;
    private final NotifyService notifyService;

    @Getter
    @SuperBuilder
    @AllArgsConstructor
    @NoArgsConstructor
    public static class Request extends Tool.ToolRequest {
        private List<Plan.PlanStep> steps;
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
        // 1. 解析上下文并组装目标计划
        RunState runState = request.getToolContext().getRunState();
        RunInfo runInfo = runState.getRunInfo();
        Plan plan = request.getSteps() == null ? null : Plan.builder().steps(request.getSteps()).build();

        // 2. 在 RunState 锁内更新会话计划与版本
        long revision;
        synchronized (runState) {
            revision = agentRepository.updateSessionPlan(runInfo.getSessionId(), plan);
        }

        // 3. 推送计划变更通知并返回生效结果
        notifyService.notifySessionChanged(runInfo.getSessionId(), revision, SessionChangeArea.PLAN);
        return Response.builder()
                .toolStatus(ToolStatus.COMPLETED)
                .plan(plan)
                .build();
    }
}
