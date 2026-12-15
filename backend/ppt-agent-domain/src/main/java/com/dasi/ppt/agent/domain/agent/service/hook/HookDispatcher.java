package com.dasi.ppt.agent.domain.agent.service.hook;

import com.dasi.ppt.agent.domain.agent.service.hook.entity.BeforeInputProcessedEvent;
import com.dasi.ppt.agent.domain.agent.service.hook.entity.BeforeModelCallEvent;
import com.dasi.ppt.agent.domain.agent.service.hook.entity.BeforeRunCompletedEvent;
import com.dasi.ppt.agent.domain.agent.service.hook.entity.RunCompletedEvent;
import com.dasi.ppt.agent.domain.agent.service.hook.entity.BeforeInputProcessedResult;
import com.dasi.ppt.agent.domain.agent.service.hook.entity.BeforeModelCallResult;
import com.dasi.ppt.agent.domain.agent.service.hook.entity.BeforeRunCompletedResult;
import lombok.RequiredArgsConstructor;
import org.springframework.core.task.AsyncTaskExecutor;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
@RequiredArgsConstructor
public class HookDispatcher {

    private final List<SyncHook<BeforeInputProcessedEvent, BeforeInputProcessedResult>> beforeInputHooks;
    private final List<AsyncHook<BeforeInputProcessedEvent>> asyncInputHooks;
    private final List<SyncHook<BeforeModelCallEvent, BeforeModelCallResult>> beforeModelHooks;
    private final List<SyncHook<BeforeRunCompletedEvent, BeforeRunCompletedResult>> beforeCompletionHooks;
    private final List<AsyncHook<RunCompletedEvent>> afterCompletionHooks;
    private final AsyncTaskExecutor asyncTaskExecutor;

    public BeforeInputProcessedResult beforeInputProcessed(BeforeInputProcessedEvent beforeInputProcessedEvent) {
        throw new UnsupportedOperationException();
    }

    public BeforeModelCallResult beforeModelCall(BeforeModelCallEvent beforeModelCallEvent) {
        throw new UnsupportedOperationException();
    }

    public BeforeRunCompletedResult beforeRunCompleted(BeforeRunCompletedEvent beforeRunCompletedEvent) {
        throw new UnsupportedOperationException();
    }

    public void afterRunCompleted(RunCompletedEvent runCompletedEvent) {
        throw new UnsupportedOperationException();
    }
}
