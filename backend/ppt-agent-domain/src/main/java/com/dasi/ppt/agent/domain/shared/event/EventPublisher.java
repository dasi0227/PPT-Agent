package com.dasi.ppt.agent.domain.shared.event;

public interface EventPublisher {

    /** 向指定会话推送事件。 */
    void publishSession(String sessionId, Event<?> event);

    /** 向指定项目下的所有会话推送事件。 */
    void publishProject(String projectId, Event<?> event);

    /** 关闭指定会话的事件连接。 */
    void closeSession(String sessionId);

    /** 关闭指定项目下所有会话的事件连接。 */
    void closeProject(String projectId);
}
