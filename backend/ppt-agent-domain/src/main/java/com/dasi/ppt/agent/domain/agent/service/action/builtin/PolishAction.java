package com.dasi.ppt.agent.domain.agent.service.action.builtin;

import com.dasi.ppt.agent.domain.gateway.ILlmGateway;
import com.dasi.ppt.agent.domain.agent.model.entity.ActionExecution;
import com.dasi.ppt.agent.domain.agent.service.run.entity.RunConfig;
import com.dasi.ppt.agent.domain.agent.service.action.result.PolishResult;
import com.dasi.ppt.agent.domain.agent.repository.IAgentRepository;
import com.dasi.ppt.agent.domain.agent.service.action.Action;
import com.dasi.ppt.agent.domain.agent.service.prompt.impl.PolishPromptAssembler;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.function.BooleanSupplier;

@Component("polish")
@RequiredArgsConstructor
public class PolishAction implements Action {

    private final PolishPromptAssembler polishPromptAssembler;
    private final ILlmGateway llmGateway;
    private final IAgentRepository agentRepository;

    @Override
    public PolishResult execute(ActionExecution actionExecution, RunConfig runConfig, BooleanSupplier cancelled) {
        throw new UnsupportedOperationException();
    }
}
