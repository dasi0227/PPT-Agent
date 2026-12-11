package com.dasi.ppt.agent.domain.agent.service.input.entity;

import com.dasi.ppt.agent.domain.agent.service.run.entity.RunScope;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.util.List;

@Getter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UserInstruction {
    private String text;
    private RunScope scope;
    private List<InputReference> references;
}
