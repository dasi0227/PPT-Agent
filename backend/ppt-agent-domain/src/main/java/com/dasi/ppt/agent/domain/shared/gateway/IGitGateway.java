package com.dasi.ppt.agent.domain.shared.gateway;

import com.dasi.ppt.agent.domain.agent.model.entity.CancellationSignal;
import com.dasi.ppt.agent.domain.project.model.enumeration.ChangeStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.nio.file.Path;
import java.util.List;

public interface IGitGateway {

    /** 暂存项目文稿并与 HEAD 比较。无变更时 files 为空列表，patch 为空字符串。 */
    StageResult stage(StageRequest request, CancellationSignal cancellation);

    /** 提交前核对暂存快照，成功后直接返回 JGit 的提交结果。 */
    CommitResult commit(CommitRequest request, CancellationSignal cancellation);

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
        private ChangeStatus status;
        private Integer insertions;
        private Integer deletions;
    }
}
