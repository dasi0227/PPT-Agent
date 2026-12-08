package com.dasi.ppt.agent.domain.agent.service.interaction;

import com.dasi.ppt.agent.domain.agent.model.entity.PendingInteraction;
import com.dasi.ppt.agent.domain.agent.model.entity.Run;
import com.dasi.ppt.agent.domain.shared.sse.EventPublisher;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

@Service
@RequiredArgsConstructor
public class InteractionService {

    private record CallKey(String runId, String toolCallId) {}

    private final EventPublisher eventPublisher;
    private final ConcurrentMap<CallKey, Interaction<?, ?>> pending = new ConcurrentHashMap<>();

    public <A> A await(Run run, String toolCallId, Interaction<?, A> interaction) {
        throw new UnsupportedOperationException();
    }

    public PendingInteraction getPending(String runId, String toolCallId) {
        throw new UnsupportedOperationException();
    }

    public List<PendingInteraction> listPending(String runId) {
        throw new UnsupportedOperationException();
    }

    public <A> void answer(
            String runId,
            String toolCallId,
            Class<? extends Interaction<?, A>> expectedType,
            A answer
    ) {
        throw new UnsupportedOperationException();
    }

    public void cancelRun(String runId) {
        throw new UnsupportedOperationException();
    }

}
