package com.dasi.ppt.agent.infrastructure.gateway;

import com.dasi.ppt.agent.domain.agent.model.entity.CancellationSignal;
import com.dasi.ppt.agent.domain.project.model.enumeration.ChangeStatus;
import com.dasi.ppt.agent.domain.shared.constant.SystemConstant;
import com.dasi.ppt.agent.domain.shared.exception.ErrorCode;
import com.dasi.ppt.agent.domain.shared.exception.GatewayException;
import com.dasi.ppt.agent.domain.shared.gateway.IGitGateway;
import org.eclipse.jgit.api.Git;
import org.eclipse.jgit.api.errors.GitAPIException;
import org.eclipse.jgit.api.errors.JGitInternalException;
import org.eclipse.jgit.diff.DiffEntry;
import org.eclipse.jgit.diff.DiffFormatter;
import org.eclipse.jgit.diff.Edit;
import org.eclipse.jgit.dircache.DirCache;
import org.eclipse.jgit.dircache.DirCacheBuilder;
import org.eclipse.jgit.dircache.DirCacheEntry;
import org.eclipse.jgit.lib.Constants;
import org.eclipse.jgit.lib.FileMode;
import org.eclipse.jgit.lib.ObjectId;
import org.eclipse.jgit.lib.ObjectInserter;
import org.eclipse.jgit.lib.PersonIdent;
import org.eclipse.jgit.lib.Ref;
import org.eclipse.jgit.lib.Repository;
import org.eclipse.jgit.lib.RepositoryState;
import org.eclipse.jgit.lib.StoredConfig;
import org.eclipse.jgit.patch.FileHeader;
import org.eclipse.jgit.revwalk.RevCommit;
import org.eclipse.jgit.storage.file.FileRepositoryBuilder;
import org.springframework.stereotype.Component;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static java.nio.file.LinkOption.NOFOLLOW_LINKS;

@Component
public class GitGateway implements IGitGateway {

    private static final String DEFAULT_AUTHOR_NAME = "Dasi";
    private static final String DEFAULT_AUTHOR_EMAIL = "dasi@local";

    @Override
    public StageResult stage(StageRequest request, CancellationSignal cancellation) {
        // 1. 准备项目独立 git 仓库
        cancellation.throwIfCancelled();
        Path repoDir = request.getRepoDir();
        Path gitDir = repoDir.resolve(Constants.DOT_GIT);
        Git git;
        try {
            if (Files.exists(gitDir)) {
                git = Git.open(gitDir.toFile());
            } else {
                git = Git.init()
                        .setDirectory(repoDir.toFile())
                        .setGitDir(gitDir.toFile())
                        .setInitialBranch(Constants.MASTER)
                        .call();
            }
        } catch (IOException | GitAPIException ex) {
            throw new GatewayException(ErrorCode.GIT_STAGE_FAILED, "准备项目 Git 仓库失败：" + ex.getMessage(), ex);
        }

        try (git) {
            // 2. 检查 git 仓库可用
            cancellation.throwIfCancelled();
            Repository repo = git.getRepository();
            if (repo.getRepositoryState() != RepositoryState.SAFE) {
                throw new GatewayException(ErrorCode.GIT_REPO_INVALID, "Git 仓库存在未完成的操作：" + repo.getRepositoryState().getDescription());
            }
            if (Files.exists(repo.getDirectory().toPath().resolve("index.lock"))) {
                throw new GatewayException(ErrorCode.GIT_REPO_INVALID, "Git 仓库存在锁文件：index.lock");
            }
            Ref headRef = repo.exactRef(Constants.HEAD);
            if (headRef == null || !headRef.isSymbolic()) {
                throw new GatewayException(ErrorCode.GIT_REPO_INVALID, "当前仓库处于游离 HEAD 状态，无法自动提交");
            }

            // 3. 按文稿白名单扫描根目录文件并重建默认暂存区
            cancellation.throwIfCancelled();
            List<String> sourceFiles;
            try (Stream<Path> entries = Files.list(repoDir)) {
                sourceFiles = entries
                        .filter(path -> Files.isRegularFile(path, NOFOLLOW_LINKS))
                        .map(path -> path.getFileName().toString())
                        .filter(name -> Pattern.compile(SystemConstant.PROJECT_FILE).matcher(name).matches())
                        .sorted(Comparator.naturalOrder())
                        .toList();
            }

            // 4.1 锁住 Git 暂存区，准备重建索引
            cancellation.throwIfCancelled();
            String branchRef = headRef.getTarget().getName();
            ObjectId headId = headRef.getObjectId();
            ObjectId treeId;
            DirCache index = repo.lockDirCache();
            try (ObjectInserter inserter = repo.newObjectInserter()) {
                DirCacheBuilder builder = index.builder();
                for (String fileName : sourceFiles) {
                    cancellation.throwIfCancelled();

                    // 4.2 把文件内容写成 Git blob 对象
                    Path filePath = repoDir.resolve(fileName);
                    byte[] content = Files.readAllBytes(filePath);
                    ObjectId blobId = inserter.insert(Constants.OBJ_BLOB, content);

                    // 4.3 建立索引条目，将文件名关联到 blob，并记录文件模式、大小和修改时间
                    DirCacheEntry entry = new DirCacheEntry(fileName);
                    entry.setFileMode(FileMode.REGULAR_FILE);
                    entry.setObjectId(blobId);
                    entry.setLength(content.length);
                    entry.setLastModified(Files.getLastModifiedTime(filePath).toInstant());
                    builder.add(entry);
                }
                // 4.4 用收集到的条目更新内存索引，生成本次暂存快照的 tree 对象
                builder.finish();
                treeId = index.writeTree(inserter);

                // 4.5 先写出 blob 和 tree 对象，再把引用它们的新索引写入锁文件
                inserter.flush();
                index.write();

                // 4.6 用锁文件替换正式索引，使新的暂存区生效
                if (!index.commit()) {
                    throw new GatewayException(ErrorCode.GIT_STAGE_FAILED, "写入默认暂存区失败");
                }
            } finally {
                // 4.7 确保异常或取消时也能释放暂存区锁
                index.unlock();
            }

            // 5. 对比 HEAD 的目录快照与本次暂存快照，收集文件状态、增删行数和具体差异
            cancellation.throwIfCancelled();
            ByteArrayOutputStream diffOutput = new ByteArrayOutputStream();
            try (DiffFormatter formatter = new DiffFormatter(diffOutput)) {
                // 5.1 重命名按删除和新增处理，补丁保留两行上下文
                formatter.setRepository(repo);
                formatter.setDetectRenames(false);
                formatter.setContext(2);

                // 5.2 比较 HEAD 与暂存快照，首次提交时 JGit 将空的 headId 视为空树
                List<DiffEntry> diffEntries = formatter.scan(headId, treeId);

                // 5.3 逐文件收集状态、增删行数和补丁
                List<FileChange> files = new ArrayList<>(diffEntries.size());
                for (DiffEntry entry : diffEntries) {
                    cancellation.throwIfCancelled();
                    ChangeStatus status = switch (entry.getChangeType()) {
                        case ADD -> ChangeStatus.ADDED;
                        case MODIFY -> ChangeStatus.MODIFIED;
                        case DELETE -> ChangeStatus.DELETED;
                        case RENAME, COPY -> throw new IllegalStateException("未启用重命名检测");
                    };
                    FileChange.FileChangeBuilder file = FileChange.builder()
                            .path(status == ChangeStatus.DELETED ? entry.getOldPath() : entry.getNewPath())
                            .status(status);

                    FileHeader header = formatter.toFileHeader(entry);
                    if (header.getPatchType() != FileHeader.PatchType.BINARY) {
                        int insertions = 0;
                        int deletions = 0;
                        for (Edit edit : header.toEditList()) {
                            insertions += edit.getLengthB();
                            deletions += edit.getLengthA();
                        }
                        file.insertions(insertions).deletions(deletions);
                    }
                    files.add(file.build());
                    formatter.format(entry);
                }
                formatter.flush();

                // 6. 汇总并返回
                StagedSnapshot stagedSnapshot = StagedSnapshot.builder()
                        .branchRef(branchRef)
                        .baseHash(headId != null ? headId.name() : "")
                        .treeHash(treeId.name())
                        .build();
                return StageResult.builder()
                        .stagedSnapshot(stagedSnapshot)
                        .files(List.copyOf(files))
                        .patch(diffOutput.toString(StandardCharsets.UTF_8))
                        .build();
            }
        } catch (IOException ex) {
            throw new GatewayException(ErrorCode.GIT_STAGE_FAILED, "暂存项目文稿失败：" + ex.getMessage(), ex);
        }
    }

    @Override
    public CommitResult commit(CommitRequest request, CancellationSignal cancellation) {
        // 1. 校验提交参数
        cancellation.throwIfCancelled();
        StagedSnapshot stagedSnapshot = request.getStagedSnapshot();
        String message = request.getMessage();
        if (message == null || message.isBlank()) {
            throw new GatewayException(ErrorCode.GIT_COMMIT_FAILED, "提交信息不能为空");
        }
        Path repoDir = request.getRepoDir();
        Path gitDir = repoDir.resolve(Constants.DOT_GIT);

        // 2. 核对仓库、目标分支、基准提交和默认暂存区，避免提交已变化的内容
        try (Repository repo = new FileRepositoryBuilder()
                .setGitDir(gitDir.toFile())
                .setWorkTree(repoDir.toFile())
                .setMustExist(true)
                .build()) {
            if (repo.getRepositoryState() != RepositoryState.SAFE) {
                throw new GatewayException(ErrorCode.GIT_REPO_INVALID, "Git 仓库存在未完成的操作：" + repo.getRepositoryState().getDescription());
            }
            if (Files.exists(repo.getDirectory().toPath().resolve("index.lock"))) {
                throw new GatewayException(ErrorCode.GIT_REPO_INVALID, "Git 仓库存在锁文件：index.lock");
            }

            Ref head = repo.exactRef(Constants.HEAD);
            if (head == null || !head.isSymbolic() || !stagedSnapshot.getBranchRef().equals(head.getTarget().getName()) || !stagedSnapshot.getBaseHash().equals(head.getObjectId() == null ? "" : head.getObjectId().name())) {
                throw new GatewayException(ErrorCode.GIT_COMMIT_FAILED, "当前分支或基准提交与暂存快照不符");
            }
            try (ObjectInserter inserter = repo.newObjectInserter()) {
                if (!stagedSnapshot.getTreeHash().equals(repo.readDirCache().writeTree(inserter).name())) {
                    throw new GatewayException(ErrorCode.GIT_COMMIT_FAILED, "暂存内容已变化");
                }
            }

            // 3. 读取仓库提交者配置，缺省使用默认身份
            StoredConfig config = repo.getConfig();
            String userName = config.getString("user", null, "name");
            String userEmail = config.getString("user", null, "email");
            PersonIdent author = new PersonIdent(
                    userName != null && !userName.isBlank() ? userName : DEFAULT_AUTHOR_NAME,
                    userEmail != null && !userEmail.isBlank() ? userEmail : DEFAULT_AUTHOR_EMAIL
            );

            // 4. 执行提交
            cancellation.throwIfCancelled();
            RevCommit commit;
            try {
                commit = Git.wrap(repo).commit()
                        .setNoVerify(true)
                        .setAllowEmpty(false)
                        .setAuthor(author)
                        .setCommitter(author)
                        .setMessage(message.strip() + "\n")
                        .call();
            } catch (GitAPIException | JGitInternalException ex) {
                throw new GatewayException(ErrorCode.GIT_COMMIT_UNCERTAIN, "Git 提交报错，写入结果未确认：" + ex.getMessage(), ex);
            }

            // 5. 用 JGit 返回的提交构建回执
            return CommitResult.builder()
                    .hash(commit.abbreviate(7).name())
                    .branch(Repository.shortenRefName(stagedSnapshot.getBranchRef()))
                    .committedAt(commit.getCommitTime() * 1000L)
                    .build();
        } catch (IOException ex) {
            throw new GatewayException(ErrorCode.GIT_REPO_INVALID, "打开项目 Git 仓库失败：" + ex.getMessage(), ex);
        }
    }
}
