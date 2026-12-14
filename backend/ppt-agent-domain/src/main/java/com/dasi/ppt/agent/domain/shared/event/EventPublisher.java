package com.dasi.ppt.agent.domain.shared.event;

public interface EventPublisher {

    void publishSession(String sessionId, Event event);

    void publishProject(String projectId, Event event);

    void closeSession(String sessionId);

    void closeProject(String projectId);
}
