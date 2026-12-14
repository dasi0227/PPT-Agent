package com.dasi.ppt.agent.infrastructure.persistence.mapper;

public interface CheckpointMapper {

    /** 判断会话是否存在返回检查点。 */
    boolean hasReturnCheckpoint(String sessionId);

    /** 删除会话的返回检查点和游离检查点。 */
    void deleteReturnAndDetachedCheckpoints(String sessionId);
}
