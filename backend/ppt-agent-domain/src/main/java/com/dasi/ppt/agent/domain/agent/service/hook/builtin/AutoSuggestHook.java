package com.dasi.ppt.agent.domain.agent.service.hook.builtin;

import com.dasi.ppt.agent.domain.agent.service.hook.entity.RunCompletedEvent;
import com.dasi.ppt.agent.domain.agent.service.action.ActionExecutor;
import com.dasi.ppt.agent.domain.agent.service.hook.AsyncHook;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class AutoSuggestHook implements AsyncHook<RunCompletedEvent> {

    private final ActionExecutor actionExecutor;

    @Override
    public void execute(RunCompletedEvent runCompletedEvent) {
        throw new UnsupportedOperationException();
    }
}
