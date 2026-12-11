package com.dasi.ppt.agent.domain.agent.service.run.entity;

import com.dasi.ppt.agent.domain.agent.model.entity.ContextEstimate;
import com.dasi.ppt.agent.domain.agent.service.run.enumeration.RunMode;
import com.dasi.ppt.agent.domain.agent.service.run.enumeration.RunStatus;
import com.dasi.ppt.agent.domain.asset.model.entity.Asset;
import com.dasi.ppt.agent.domain.project.model.entity.ChangeTarget;
import com.dasi.ppt.agent.domain.project.model.entity.DeckChange;
import lombok.*;

import java.util.LinkedHashMap;
import java.util.Map;

@Builder
@Data
@AllArgsConstructor
@NoArgsConstructor
public class RunState {

    private final Map<ChangeTarget, DeckChange> fileChanges = new LinkedHashMap<>();
    private final Map<String, String> readBaselines = new LinkedHashMap<>();
    private final Map<String, String> reviewBaselines = new LinkedHashMap<>();
    private final Map<String, Asset> activeSkills = new LinkedHashMap<>();
    private final Map<String, Asset> activeComponents = new LinkedHashMap<>();

    private RunInfo runInfo;
    private RunStat runStat;
    private RunMode runMode;
    private RunScope runScope;
    private RunStatus runStatus;
    private RunConfig runConfig;

    private ContextEstimate contextEstimate;
}
