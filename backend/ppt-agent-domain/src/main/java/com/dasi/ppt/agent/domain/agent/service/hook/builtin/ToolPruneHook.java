package com.dasi.ppt.agent.domain.agent.service.hook.builtin;

import com.dasi.ppt.agent.domain.shared.gateway.IJevGateway;
import com.dasi.ppt.agent.domain.agent.service.hook.entity.BeforeModelCallEvent;
import com.dasi.ppt.agent.domain.agent.service.hook.entity.BeforeModelCallResult;
import com.dasi.ppt.agent.domain.agent.service.prompt.impl.PrunePrompt;
import com.dasi.ppt.agent.domain.agent.service.hook.SyncHook;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class ToolPruneHook implements SyncHook<BeforeModelCallEvent, BeforeModelCallResult> {

    private final IJevGateway jevGateway;
    private final PrunePrompt prunePrompt;

    @Override
    public BeforeModelCallResult execute(BeforeModelCallEvent beforeModelCallEvent, BeforeModelCallResult currentResult) {
        throw new UnsupportedOperationException();
    }
}
