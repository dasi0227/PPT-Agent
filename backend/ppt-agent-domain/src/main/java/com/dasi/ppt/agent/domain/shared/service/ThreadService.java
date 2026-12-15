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

    /** 将任务绑定到当前线程。 */
    public void bind(Future<?> task) {
        currentTask.set(task);
    }

    /** 获取当前线程绑定的任务。 */
    public Future<?> current() {
        return currentTask.get();
    }

    /** 清理当前线程绑定的任务。 */
    public void clear() {
        currentTask.remove();
    }

    /** 登记运行 ID 对应的异步任务。 */
    public void registerTask(String runId, Future<?> task) {
        tasksByRunId.put(runId, task);
    }

    /** 查询运行 ID 对应的异步任务。 */
    public Future<?> findTask(String runId) {
        return tasksByRunId.get(runId);
    }

    /** 移除运行 ID 对应的异步任务。 */
    public void removeTask(String runId) {
        tasksByRunId.remove(runId);
    }

    /** 为当前任务登记取消回调。 */
    public void registerCancellation(Runnable cancellation) {
        cancellationsByTask.put(current(), cancellation);
    }

    /** 移除并返回指定任务的取消回调。 */
    public Runnable removeCancellation(Future<?> task) {
        return cancellationsByTask.remove(task);
    }
}
