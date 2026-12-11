package com.dasi.ppt.agent.domain.agent.model.entity;

import com.dasi.ppt.agent.domain.agent.service.input.enumeration.InstructionDecision;
import com.dasi.ppt.agent.domain.agent.service.run.entity.RunScope;
import com.dasi.ppt.agent.domain.agent.service.run.enumeration.RunMode;
import com.dasi.ppt.agent.domain.project.model.entity.DeckChange;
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
    private InstructionDecision intent;
    private String candidateReply;
    private Plan plan;
    private RunScope runScope;
    private List<DeckChange> changes;
    private List<String> pendingScreenshotCheckSlideIds;
}
