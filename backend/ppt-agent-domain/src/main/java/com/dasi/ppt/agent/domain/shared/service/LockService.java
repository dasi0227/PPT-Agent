package com.dasi.ppt.agent.domain.shared.service;

import org.springframework.stereotype.Service;

import java.util.stream.IntStream;

@Service
public class LockService {

    // 项目锁
    private final Object[] projectLocks = IntStream.range(0, 64).mapToObj(index -> new Object()).toArray();
    // 页面锁
    private final Object[] slideLocks = IntStream.range(0, 64).mapToObj(index -> new Object()).toArray();

    public Object projectLock(String projectId) {
        return projectLocks[Math.floorMod(projectId.hashCode(), projectLocks.length)];
    }

    public Object slideLock(String projectId, String slideId) {
        String slideLockKey = projectId + "/" + slideId;
        return slideLocks[Math.floorMod(slideLockKey.hashCode(), slideLocks.length)];
    }
}
