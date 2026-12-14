package com.dasi.ppt.agent.domain.agent.service.hook;

public interface SyncHook<E, R> {

    /** 同步执行钩子并返回处理结果。 */
    R execute(E event, R currentResult);
}
