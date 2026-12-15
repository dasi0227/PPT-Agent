package com.dasi.ppt.agent.domain.agent.service.hook.entity;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.util.List;

@Builder
@Getter
@AllArgsConstructor
@NoArgsConstructor
public class BeforeRunCompletedResult {
    private boolean completed;
    private List<String> issues;
}
