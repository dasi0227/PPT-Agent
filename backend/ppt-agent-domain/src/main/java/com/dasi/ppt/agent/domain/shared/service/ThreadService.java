package com.dasi.ppt.agent.domain.shared.service;

import lombok.Builder;
import org.springframework.stereotype.Service;

import java.util.Map;
import java.util.concurrent.CancellationException;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;

@Service
public class ThreadService {

    private final ThreadLocal<Task> currentTask = new ThreadLocal<>();
    private final Map<String, Task> tasksByRunId = new ConcurrentHashMap<>();
    private final Map<String, Task> tasksByActionId = new ConcurrentHashMap<>();

    @Builder
    public static class Task {
        @Builder.Default
        private AtomicBoolean cancelled = new AtomicBoolean();

        /** 判断任务是否已收到取消请求。 */
        public boolean isCancelled() {
            return cancelled.get();
        }
    }

    /** 将任务绑定到当前线程。 */
    public void bind(Task task) {
        currentTask.set(task);
    }

    /** 获取当前线程绑定的任务。 */
    public Task current() {
        return currentTask.get();
    }

    /** 清理当前线程绑定的任务。 */
    public void clear() {
        currentTask.remove();
    }

    /** 登记并返回指定运行的任务。 */
    public Task registerRunTask(String runId) {
        return tasksByRunId.computeIfAbsent(runId, id -> Task.builder().build());
    }

    /** 请求取消指定运行的任务。 */
    public boolean cancelRunTask(String runId) {
        return cancelTask(tasksByRunId.get(runId));
    }

    /** 移除指定运行的任务。 */
    public void removeRunTask(String runId) {
        tasksByRunId.remove(runId);
    }

    /** 登记并返回指定操作的任务。 */
    public Task registerActionTask(String actionId) {
        return tasksByActionId.computeIfAbsent(actionId, id -> Task.builder().build());
    }

    /** 请求取消指定操作的任务。 */
    public boolean cancelActionTask(String actionId) {
        return cancelTask(tasksByActionId.get(actionId));
    }

    /** 移除指定操作的任务。 */
    public void removeActionTask(String actionId) {
        tasksByActionId.remove(actionId);
    }

    /** 检查当前线程绑定的任务是否已取消。 */
    public void checkCancelled() {
        Task task = current();
        if (task != null && task.isCancelled()) {
            throw new CancellationException();
        }
    }

    private boolean cancelTask(Task task) {
        return task != null && task.cancelled.compareAndSet(false, true);
    }
}
