package com.dasi.ppt.agent.interfaces.sse;

import com.dasi.ppt.agent.domain.shared.event.Event;
import com.dasi.ppt.agent.domain.shared.event.EventPublisher;
import lombok.Builder;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.springframework.context.event.ContextClosedEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArraySet;

@Component
@RequiredArgsConstructor
public class SseEventPublisher implements EventPublisher {

    private final ObjectMapper objectMapper;
    private final Map<String, Subscription> connections = new ConcurrentHashMap<>();

    @Getter
    @Builder
    private static class Subscription {
        private final String projectId;
        private final Set<SseEmitter> emitters = new CopyOnWriteArraySet<>();
    }

    public SseEmitter subscribe(String projectId, String sessionId) {
        // 1. 每个窗口独立订阅和清理
        SseEmitter emitter = new SseEmitter(0L);
        emitter.onCompletion(() -> remove(sessionId, emitter));
        emitter.onTimeout(() -> remove(sessionId, emitter));
        emitter.onError(error -> remove(sessionId, emitter));

        // 2. 按会话 ID 原子地登记窗口连接
        connections.compute(sessionId, (id, current) -> {
            if (current == null) {
                current = Subscription.builder().projectId(projectId).build();
            }
            current.getEmitters().add(emitter);
            return current;
        });
        return emitter;
    }

    @Override
    public void publishSession(String sessionId, Event event) {
        Subscription subscription = connections.get(sessionId);
        if (subscription != null) {
            send(sessionId, subscription, event);
        }
    }

    @Override
    public void publishProject(String projectId, Event event) {
        connections.forEach((sessionId, subscription) -> {
            if (projectId.equals(subscription.getProjectId())) {
                send(sessionId, subscription, event);
            }
        });
    }

    @Override
    public void closeSession(String sessionId) {
        Subscription subscription = connections.remove(sessionId);
        if (subscription != null) {
            subscription.getEmitters().forEach(SseEmitter::complete);
        }
    }

    @Override
    public void closeProject(String projectId) {
        connections.forEach((sessionId, subscription) -> {
            if (projectId.equals(subscription.getProjectId()) && connections.remove(sessionId, subscription)) {
                subscription.getEmitters().forEach(SseEmitter::complete);
            }
        });
    }

    private void send(String sessionId, Subscription subscription, Event event) {
        String eventName = event.eventName();
        String eventJson = objectMapper.writeValueAsString(event);
        for (SseEmitter emitter : subscription.getEmitters()) {
            try {
                emitter.send(SseEmitter.event().name(eventName).data(eventJson));
            } catch (IOException | IllegalStateException disconnected) {
                remove(sessionId, emitter);
            }
        }
    }

    private void remove(String sessionId, SseEmitter emitter) {
        connections.computeIfPresent(sessionId, (id, subscription) -> {
            subscription.getEmitters().remove(emitter);
            return subscription.getEmitters().isEmpty() ? null : subscription;
        });
    }

    @EventListener(ContextClosedEvent.class)
    public void shutdown() {
        connections.keySet().forEach(this::closeSession);
    }
}
