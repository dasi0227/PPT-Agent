package com.dasi.ppt.agent.infrastructure.persistence.mapper;

import com.dasi.ppt.agent.infrastructure.persistence.po.RunPo;
import org.apache.ibatis.annotations.Param;

public interface RunMapper {

    /** 按 ID 查询运行记录。 */
    RunPo findRun(String runId);

    /** 提交运行结果及最终回复。 */
    int completeRun(RunPo runPo);

    /** 更新运行的执行模式。 */
    void updateRunMode(@Param("runId") String runId, @Param("runMode") String runMode, @Param("updatedAt") long updatedAt);

    /** 更新运行的幻灯片作用域。 */
    void updateRunScope(@Param("runId") String runId, @Param("runScope") String runScope, @Param("updatedAt") long updatedAt);
}
