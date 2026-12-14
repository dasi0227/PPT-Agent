package com.dasi.ppt.agent.domain.agent.service.hook;

public interface AsyncHook<E> {

    /** 异步执行钩子逻辑。 */
    void execute(E event);
}
