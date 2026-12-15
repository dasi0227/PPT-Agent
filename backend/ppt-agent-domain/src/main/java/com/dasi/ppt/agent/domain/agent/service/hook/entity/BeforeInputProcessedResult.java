package com.dasi.ppt.agent.domain.agent.service.hook.entity;

import com.dasi.ppt.agent.domain.agent.service.input.enumeration.InstructionDecision;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Builder
@Getter
@AllArgsConstructor
@NoArgsConstructor
public class BeforeInputProcessedResult {
    private InstructionDecision instructionDecision;
}
