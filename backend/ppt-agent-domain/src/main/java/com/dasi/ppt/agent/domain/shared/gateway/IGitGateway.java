package com.dasi.ppt.agent.domain.shared.gateway;

import com.dasi.ppt.agent.domain.agent.service.change.enumeration.ChangeType;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.nio.file.Path;
import java.util.List;

public interface IGitGateway {

    /** 暂存工作区变更并返回差异。 */
    StageResult stage(StageRequest request);

    /** 提交已暂存的变更。 */
    CommitResult commit(CommitRequest request);

    @Builder
    @Getter
    @AllArgsConstructor
    @NoArgsConstructor
    class StageRequest {
        private Path repoDir;
    }

    @Builder
    @Getter
    @AllArgsConstructor
    @NoArgsConstructor
    class StageResult {
        private StagedSnapshot stagedSnapshot;
        private List<FileChange> files;
        private String patch;
    }

    @Builder
    @Getter
    @AllArgsConstructor
    @NoArgsConstructor
    class CommitRequest {
        private Path repoDir;
        private StagedSnapshot stagedSnapshot;
        private String message;
    }

    @Builder
    @Getter
    @AllArgsConstructor
    @NoArgsConstructor
    class CommitResult {
        private String hash;
        private String branch;
        private long committedAt;
    }

    @Builder
    @Getter
    @AllArgsConstructor
    @NoArgsConstructor
    class StagedSnapshot {
        private String branchRef;
        private String baseHash;
        private String treeHash;
    }

    @Builder
    @Getter
    @AllArgsConstructor
    @NoArgsConstructor
    class FileChange {
        private String path;
        private ChangeType changeType;
        private Integer insertions;
        private Integer deletions;
    }
}
