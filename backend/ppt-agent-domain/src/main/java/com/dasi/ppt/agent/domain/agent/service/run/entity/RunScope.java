package com.dasi.ppt.agent.domain.agent.service.run.entity;

import lombok.*;

import java.util.List;

@Builder
@Data
@AllArgsConstructor
@NoArgsConstructor
public class RunScope {
    private List<String> slideIds;
}
