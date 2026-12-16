package com.dasi.ppt.agent.domain.shared.service;

import org.springframework.stereotype.Service;

import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CancellationException;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Future;

@Service
public class ThreadService {

    private final ThreadLocal<Future<?>> currentTask = new ThreadLocal<>();
    private final Map<String, Future<?>> tasksByRunId = new ConcurrentHashMap<>();
    private final Map<String, Future<?>> tasksByActionId = new ConcurrentHashMap<>();
    private final Map<Future<?>, Set<Runnable>> cancellationsByTask = new ConcurrentHashMap<>();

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

    /** 检查当前线程绑定的任务是否已取消。 */
    public void checkCancelled() {
        Future<?> task = current();
        if (task != null && task.isCancelled()) {
            throw new CancellationException();
        }
    }

    /** 登记运行 ID 对应的异步任务。 */
    public void registerRunTask(String runId, Future<?> task) {
        tasksByRunId.put(runId, task);
    }

    /** 取消运行 ID 对应的异步任务。 */
    public boolean cancelRunTask(String runId) {
        return cancelTask(tasksByRunId.get(runId));
    }

    /** 移除运行 ID 对应的异步任务。 */
    public void removeRunTask(String runId) {
        releaseCancellations(tasksByRunId.remove(runId));
    }

    /** 登记操作执行 ID 对应的异步任务。 */
    public void registerActionTask(String actionId, Future<?> task) {
        tasksByActionId.put(actionId, task);
    }

    /** 取消操作执行 ID 对应的异步任务。 */
    public boolean cancelActionTask(String actionId) {
        return cancelTask(tasksByActionId.get(actionId));
    }

    /** 移除操作执行 ID 对应的异步任务。 */
    public void removeActionTask(String actionId) {
        releaseCancellations(tasksByActionId.remove(actionId));
    }

    /** 为当前任务登记取消回调。 */
    public void registerCancellation(Runnable cancellation) {
        Future<?> task = current();
        if (task == null) {
            return;
        }

        // 1. 同一任务的并行调用分别登记回调
        cancellationsByTask.compute(task, (key, cancellations) -> {
            if (cancellations == null) {
                cancellations = new LinkedHashSet<>();
            }
            cancellations.add(cancellation);
            return cancellations;
        });

        // 2. 补执行登记前或登记期间已发生的取消
        if (task.isCancelled()) {
            releaseCancellations(task);
        }
    }

    /** 移除当前任务的指定取消回调。 */
    public void removeCancellation(Runnable cancellation) {
        Future<?> task = current();
        if (task == null) {
            return;
        }
        cancellationsByTask.computeIfPresent(task, (key, cancellations) -> {
            cancellations.remove(cancellation);
            return cancellations.isEmpty() ? null : cancellations;
        });
    }

    private boolean cancelTask(Future<?> task) {
        if (task == null || task.isDone() || !task.cancel(true)) {
            return false;
        }
        releaseCancellations(task);
        return true;
    }

    private void releaseCancellations(Future<?> task) {
        if (task == null) {
            return;
        }

        // 1. 一次性取出回调，正常结束的任务只清理登记
        Set<Runnable> cancellations = cancellationsByTask.remove(task);
        if (cancellations == null || !task.isCancelled()) {
            return;
        }

        // 2. 执行全部取消回调后再抛出回调异常
        RuntimeException failure = null;
        for (Runnable cancellation : cancellations) {
            try {
                cancellation.run();
            } catch (RuntimeException ex) {
                if (failure == null) {
                    failure = ex;
                } else if (failure != ex) {
                    failure.addSuppressed(ex);
                }
            }
        }
        if (failure != null) {
            throw failure;
        }
    }
}
