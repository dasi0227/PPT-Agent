package com.dasi.ppt.agent.domain.shared.gateway;

import com.dasi.ppt.agent.domain.agent.model.entity.CancellationSignal;
import com.dasi.ppt.agent.domain.project.model.enumeration.ChangeStatus;
import lombok.Builder;
import lombok.Getter;
import org.jspecify.annotations.NonNull;

import java.nio.file.Path;
import java.util.List;

public interface IGitGateway {

    /** 暂存项目文稿并与 HEAD 比较。无变更时 files 为空列表，patch 为空字符串。 */
    StageResult stage(StageRequest request, @NonNull CancellationSignal cancellation);

    /** 提交前核对暂存快照，成功后直接返回 JGit 的提交结果。 */
    CommitResult commit(CommitRequest request, @NonNull CancellationSignal cancellation);

    @Builder
    @Getter
    class StageRequest {
        private final Path repoDir;
    }

    @Builder
    @Getter
    class StageResult {
        private final StagedSnapshot stagedSnapshot;
        private final List<FileChange> files;
        private final String patch;
    }

    @Builder
    @Getter
    class CommitRequest {
        private final Path repoDir;
        private final StagedSnapshot stagedSnapshot;
        private final String message;
    }

    @Builder
    @Getter
    class CommitResult {
        private final String hash;
        private final String branch;
        private final long committedAt;
    }

    @Builder
    @Getter
    class StagedSnapshot {
        private final String branchRef;
        private final String baseHash;
        private final String treeHash;
    }

    @Builder
    @Getter
    class FileChange {
        private final String path;
        private final ChangeStatus status;
        private final Integer insertions;
        private final Integer deletions;
    }
}
