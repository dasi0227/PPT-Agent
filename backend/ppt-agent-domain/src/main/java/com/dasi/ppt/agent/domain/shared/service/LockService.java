package com.dasi.ppt.agent.domain.shared.service;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.concurrent.CancellationException;
import java.util.concurrent.locks.ReentrantLock;
import java.util.function.Supplier;
import java.util.stream.IntStream;

@Service
@RequiredArgsConstructor
public class LockService {

    private final ThreadService threadService;
    private final ReentrantLock[] projectLocks = IntStream.range(0, 64).mapToObj(index -> new ReentrantLock()).toArray(ReentrantLock[]::new);

    /** 在项目锁内执行操作并返回结果。 */
    public <T> T withProjectLock(String projectId, Supplier<T> operation) {
        // 1. 等待项目锁，响应任务中断
        ReentrantLock projectLock = projectLocks[Math.floorMod(projectId.hashCode(), projectLocks.length)];
        try {
            projectLock.lockInterruptibly();
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new CancellationException();
        }

        // 2. 获锁后复核取消状态，再执行操作
        try {
            threadService.checkCancelled();
            return operation.get();
        } finally {
            projectLock.unlock();
        }
    }

    /** 在项目锁内执行无返回值的操作。 */
    public void withProjectLock(String projectId, Runnable operation) {
        withProjectLock(projectId, () -> {
            operation.run();
            return null;
        });
    }
}
