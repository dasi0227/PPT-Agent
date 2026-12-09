package com.dasi.ppt.agent.infrastructure.persistence.mapper;

import org.apache.ibatis.annotations.Param;

public interface RunMapper {

    void updateRunMode(@Param("runId") String runId, @Param("runMode") String runMode, @Param("updatedAt") long updatedAt);

    void updateRunScope(@Param("runId") String runId, @Param("runScope") String runScope, @Param("updatedAt") long updatedAt);
}
