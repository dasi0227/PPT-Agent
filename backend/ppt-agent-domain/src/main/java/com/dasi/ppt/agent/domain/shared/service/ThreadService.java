package com.dasi.ppt.agent.domain.shared.service;

import org.springframework.stereotype.Service;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Future;

@Service
public class ThreadService {

    private final ThreadLocal<Future<?>> currentTask = new ThreadLocal<>();
    private final Map<String, Future<?>> tasksByRunId = new ConcurrentHashMap<>();
    private final Map<Future<?>, Runnable> cancellationsByTask = new ConcurrentHashMap<>();

    public void bind(Future<?> task) {
        currentTask.set(task);
    }

    public Future<?> current() {
        return currentTask.get();
    }

    public void clear() {
        currentTask.remove();
    }

    public void registerTask(String runId, Future<?> task) {
        tasksByRunId.put(runId, task);
    }

    public Future<?> findTask(String runId) {
        return tasksByRunId.get(runId);
    }

    public void removeTask(String runId) {
        tasksByRunId.remove(runId);
    }

    public void registerCancellation(Runnable cancellation) {
        cancellationsByTask.put(current(), cancellation);
    }

    public Runnable removeCancellation(Future<?> task) {
        return cancellationsByTask.remove(task);
    }
}
