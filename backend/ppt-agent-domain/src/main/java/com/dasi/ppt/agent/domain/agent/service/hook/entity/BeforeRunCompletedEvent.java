package com.dasi.ppt.agent.domain.agent.service.hook.entity;

import com.dasi.ppt.agent.domain.shared.enumeration.IntentDecision;
import com.dasi.ppt.agent.domain.agent.service.run.entity.RunScope;
import com.dasi.ppt.agent.domain.agent.service.run.enumeration.RunMode;
import com.dasi.ppt.agent.domain.agent.service.change.entity.Change;
import com.dasi.ppt.agent.domain.shared.entity.Plan;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.util.List;

@Builder
@Getter
@AllArgsConstructor
@NoArgsConstructor
public class BeforeRunCompletedEvent {
    private RunMode runMode;
    private IntentDecision intent;
    private String candidateReply;
    private Plan plan;
    private RunScope runScope;
    private List<Change> changes;
    private List<String> pendingScreenshotCheckSlideIds;
}
