package com.dasi.ppt.agent.domain.agent.service.run.entity;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Builder
@Data
@AllArgsConstructor
@NoArgsConstructor
public class RunInfo {
    private String id;
    private String projectId;
    private String sessionId;
    private String responseMessageId;
    private String errorCode;
    private String errorMessage;
    private long createdAt;
    private long updatedAt;
}
