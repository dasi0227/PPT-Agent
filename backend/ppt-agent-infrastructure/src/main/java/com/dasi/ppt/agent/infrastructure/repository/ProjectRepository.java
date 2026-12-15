package com.dasi.ppt.agent.infrastructure.repository;

import com.dasi.ppt.agent.domain.shared.entity.Appearance;
import com.dasi.ppt.agent.domain.shared.entity.Plan;
import com.dasi.ppt.agent.domain.shared.entity.Session;
import com.dasi.ppt.agent.domain.agent.service.run.enumeration.RunStatus;
import com.dasi.ppt.agent.domain.project.model.entity.Project;
import com.dasi.ppt.agent.domain.project.repository.IProjectRepository;
import com.dasi.ppt.agent.domain.shared.enumeration.AssetType;
import com.dasi.ppt.agent.domain.shared.enumeration.DecorationPosition;
import com.dasi.ppt.agent.domain.shared.service.PathService;
import com.dasi.ppt.agent.infrastructure.persistence.mapper.AssetMapper;
import com.dasi.ppt.agent.infrastructure.persistence.mapper.ProjectMapper;
import com.dasi.ppt.agent.infrastructure.persistence.mapper.SessionMapper;
import com.dasi.ppt.agent.infrastructure.persistence.po.AssetPo;
import com.dasi.ppt.agent.infrastructure.persistence.po.ProjectPo;
import com.dasi.ppt.agent.infrastructure.persistence.po.SessionPo;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.util.FileSystemUtils;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.util.List;

import static java.nio.file.LinkOption.NOFOLLOW_LINKS;
import static java.nio.file.StandardCopyOption.ATOMIC_MOVE;

@Slf4j
@Repository
@RequiredArgsConstructor
public class ProjectRepository implements IProjectRepository {

    private final ProjectMapper projectMapper;
    private final AssetMapper assetMapper;
    private final SessionMapper sessionMapper;
    private final ObjectMapper objectMapper;
    private final PathService pathService;

    public void recoverProjectDeletions() {
        DirectoryStream<Path> entries;
        try {
            entries = Files.newDirectoryStream(pathService.projectsRoot());
        } catch (NoSuchFileException ex) {
            return;
        } catch (IOException ex) {
            throw new UncheckedIOException(ex);
        }
        try (entries) {
            for (Path deletingDirectory : entries) {
                String projectId = pathService.projectIdFromDeletingDirectory(deletingDirectory.getFileName().toString());
                if (projectId == null) continue;
                if (projectMapper.findProjectAppearance(projectId) != null) {
                    // 恢复未提交删除的项目
                    Files.move(deletingDirectory, pathService.projectDirectory(projectId), ATOMIC_MOVE);
                } else {
                    // 清理已删除项目的暂存目录
                    FileSystemUtils.deleteRecursively(deletingDirectory);
                }
            }
        } catch (IOException ex) {
            throw new UncheckedIOException(ex);
        }
    }

    @Override
    public List<Project> listProjects() {
        return projectMapper.listProjects()
                .stream()
                .map(ProjectRepository::toEntity)
                .toList();
    }

    @Override
    public void insertProject(Project project) {
        projectMapper.insertProject(toPo(project));
    }

    @Override
    public int updateProjectTitle(String projectId, String title, long updatedAt) {
        return projectMapper.updateProjectTitle(projectId, title, updatedAt);
    }

    @Override
    public Session findSession(String sessionId) {
        return toEntity(sessionMapper.findSession(sessionId));
    }

    @Override
    public List<Session> listProjectSessions(String projectId) {
        return sessionMapper.listProjectSessions(projectId)
                .stream()
                .map(this::toEntity)
                .toList();
    }

    @Override
    public int insertSession(Session session) {
        return sessionMapper.insertSession(toPo(session));
    }

    @Override
    public void updateSessionTitle(String sessionId, String title, long updatedAt) {
        sessionMapper.updateSessionTitle(sessionId, title, updatedAt);
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public int deleteProject(String projectId) {
        int deleted = projectMapper.deleteProject(projectId);
        if (deleted > 0) {
            // 1. 将已有项目目录原子重命名为暂存目录
            Path projectDirectory = pathService.projectDirectory(projectId);
            Path deletingDirectory = pathService.deletingDirectory(projectId);
            try {
                Files.move(projectDirectory, deletingDirectory, ATOMIC_MOVE);
            } catch (NoSuchFileException ex) {
                return deleted;
            } catch (IOException ex) {
                throw new UncheckedIOException(ex);
            }
            // 2. 事务回滚时恢复目录，提交时清理暂存目录
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCompletion(int transactionStatus) {
                    try {
                        if (transactionStatus == STATUS_ROLLED_BACK) {
                            Files.move(deletingDirectory, projectDirectory, ATOMIC_MOVE);
                        } else if (transactionStatus == STATUS_COMMITTED) {
                            FileSystemUtils.deleteRecursively(deletingDirectory);
                        }
                    } catch (IOException ex) {
                        log.error("项目删除暂存目录处理失败，将在下次启动时重试：{}", deletingDirectory, ex);
                    }
                }
            });
        }
        return deleted;
    }

    @Override
    public boolean hasPendingProjectDeletion(String projectId) {
        return Files.exists(pathService.deletingDirectory(projectId), NOFOLLOW_LINKS);
    }

    @Override
    public boolean isProjectBusy(String projectId, String excludeRunId) {
        return projectMapper.hasActiveDocumentOperation(projectId, excludeRunId);
    }

    @Override
    public String findProjectTitle(String projectId) {
        return projectMapper.findProjectTitle(projectId);
    }

    @Override
    public Project findProjectAppearance(String projectId) {
        return toEntity(projectMapper.findProjectAppearance(projectId));
    }

    @Override
    public Appearance findRenderAppearance(String projectId) {
        return AppearanceConverter.toEntity(projectMapper.findRenderAppearance(projectId));
    }

    @Override
    public Boolean isThemeAvailable(String themeId) {
        AssetPo assetPo = assetMapper.findAssetById(themeId);
        if (assetPo == null) return null;
        return AssetType.fromValue(assetPo.getAssetType()) == AssetType.THEME
                && assetPo.getEnabled()
                && !assetPo.getContent().isBlank();
    }

    @Override
    public int updateProjectTheme(Project project) {
        return projectMapper.updateProjectTheme(toPo(project));
    }

    @Override
    public int updateProjectPositions(Project project) {
        return projectMapper.updateProjectPositions(toPo(project));
    }

    @Override
    public byte[] findProjectLogo(String projectId) {
        ProjectPo projectPo = projectMapper.findProjectLogo(projectId);
        return projectPo == null ? null : projectPo.getLogo();
    }

    @Override
    public int updateProjectLogo(Project project) {
        return projectMapper.updateProjectLogo(toPo(project));
    }

    @Override
    public int updateProjectTime(String projectId, long updatedAt) {
        return projectMapper.updateProjectTime(projectId, updatedAt);
    }

    private static SessionPo toPo(Session session) {
        return SessionPo.builder()
                .id(session.getId())
                .projectId(session.getProjectId())
                .title(session.getTitle())
                .updatedAt(session.getUpdatedAt())
                .build();
    }

    private Session toEntity(SessionPo sessionPo) {
        if (sessionPo == null) return null;
        return Session.builder()
                .id(sessionPo.getId())
                .projectId(sessionPo.getProjectId())
                .revision(sessionPo.getRevision())
                .plan(sessionPo.getPlan() == null ? null : objectMapper.readValue(sessionPo.getPlan(), Plan.class))
                .title(sessionPo.getTitle())
                .updatedAt(sessionPo.getUpdatedAt())
                .runStatus(sessionPo.getRunStatus() == null ? null : RunStatus.fromValue(sessionPo.getRunStatus()))
                .hasActiveActions(sessionPo.isHasActiveActions())
                .build();
    }

    private static Project toEntity(ProjectPo projectPo) {
        if (projectPo == null) return null;
        return Project.builder()
                .id(projectPo.getId())
                .title(projectPo.getTitle())
                .theme(projectPo.getTheme())
                .slidePaginationPosition(position(projectPo.getSlidePaginationPosition()))
                .deckTitlePosition(position(projectPo.getDeckTitlePosition()))
                .chapterTitlePosition(position(projectPo.getChapterTitlePosition()))
                .logoPosition(position(projectPo.getProjectLogoPosition()))
                .logoPresent(projectPo.isLogoPresent())
                .updatedAt(projectPo.getUpdatedAt())
                .build();
    }

    private static ProjectPo toPo(Project project) {
        return ProjectPo.builder()
                .id(project.getId())
                .title(project.getTitle())
                .theme(project.getTheme())
                .logo(project.getLogo())
                .slidePaginationPosition(value(project.getSlidePaginationPosition()))
                .deckTitlePosition(value(project.getDeckTitlePosition()))
                .chapterTitlePosition(value(project.getChapterTitlePosition()))
                .projectLogoPosition(value(project.getLogoPosition()))
                .updatedAt(project.getUpdatedAt())
                .build();
    }

    private static DecorationPosition position(String positionValue) {
        return positionValue == null ? null : DecorationPosition.fromValue(positionValue);
    }

    private static String value(DecorationPosition decorationPosition) {
        return decorationPosition == null ? null : decorationPosition.getValue();
    }
}
