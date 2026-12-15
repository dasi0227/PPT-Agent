package com.dasi.ppt.agent.domain.agent.service.run.entity;

import com.dasi.ppt.agent.domain.agent.service.run.enumeration.RunMode;
import com.dasi.ppt.agent.domain.agent.service.run.enumeration.RunStatus;
import com.dasi.ppt.agent.domain.asset.model.entity.Asset;
import com.dasi.ppt.agent.domain.agent.service.change.entity.Change;
import com.dasi.ppt.agent.domain.shared.entity.ContextEstimate;
import lombok.*;

import java.util.List;
import java.util.Map;

@Builder
@Data
@AllArgsConstructor
@NoArgsConstructor
public class RunState {

    // 运行信息
    private RunInfo runInfo;
    private RunStat runStat;
    private RunMode runMode;
    private RunScope runScope;
    private RunStatus runStatus;
    private RunConfig runConfig;

    // 资源
    private List<Asset> availableSkills;
    private List<Asset> availableComponents;
    private Map<String, Asset> activeSkills;
    private Map<String, Asset> activeComponents;

    // 文件基准与净变更
    private Map<String, String> readBaselines;
    private Map<String, String> reviewBaselines;
    private Map<String, String> renderBaselines;
    private Map<String, Change> fileChanges;

    // 上下文估算
    private ContextEstimate contextEstimate;
}
