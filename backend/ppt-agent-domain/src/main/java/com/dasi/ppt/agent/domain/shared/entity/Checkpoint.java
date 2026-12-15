package com.dasi.ppt.agent.domain.shared.entity;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Builder
@Data
@AllArgsConstructor
@NoArgsConstructor
public class Checkpoint {
    private String sessionId;
    private String messageId;
    private CheckpointSnapshot snapshot;
}
