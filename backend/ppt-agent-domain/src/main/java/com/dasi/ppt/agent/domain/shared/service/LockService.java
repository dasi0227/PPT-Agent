package com.dasi.ppt.agent.domain.shared.service;

import org.springframework.stereotype.Service;

import java.util.stream.IntStream;

@Service
public class LockService {

    private final Object[] projectLocks = IntStream.range(0, 64).mapToObj(index -> new Object()).toArray();

    /** 获取项目对应的锁对象。 */
    public Object projectLock(String projectId) {
        return projectLocks[Math.floorMod(projectId.hashCode(), projectLocks.length)];
    }
}
