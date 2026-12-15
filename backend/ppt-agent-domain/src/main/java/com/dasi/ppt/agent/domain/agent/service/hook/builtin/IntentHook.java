package com.dasi.ppt.agent.domain.agent.service.hook.builtin;

import com.dasi.ppt.agent.domain.shared.gateway.IJevGateway;
import com.dasi.ppt.agent.domain.agent.service.hook.entity.BeforeInputProcessedEvent;
import com.dasi.ppt.agent.domain.agent.service.hook.entity.BeforeInputProcessedResult;
import com.dasi.ppt.agent.domain.agent.service.prompt.impl.IntentPrompt;
import com.dasi.ppt.agent.domain.agent.service.hook.SyncHook;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class IntentHook implements SyncHook<BeforeInputProcessedEvent, BeforeInputProcessedResult> {

    private final IJevGateway jevGateway;
    private final IntentPrompt intentPrompt;

    @Override
    public BeforeInputProcessedResult execute(BeforeInputProcessedEvent beforeInputProcessedEvent, BeforeInputProcessedResult currentResult) {
        throw new UnsupportedOperationException();
    }
}
