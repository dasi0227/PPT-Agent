package com.dasi.ppt.agent.domain.project.service;

import com.dasi.ppt.agent.domain.project.model.entity.Project;
import com.dasi.ppt.agent.domain.project.repository.IProjectRepository;
import com.dasi.ppt.agent.domain.setting.model.entity.FileOpenSettings;
import com.dasi.ppt.agent.domain.setting.service.SettingService;
import com.dasi.ppt.agent.domain.shared.entity.Constraint;
import com.dasi.ppt.agent.domain.shared.entity.Meta;
import com.dasi.ppt.agent.domain.shared.entity.Outline;
import com.dasi.ppt.agent.domain.shared.entity.Spec;
import com.dasi.ppt.agent.domain.shared.enumeration.DecorationPosition;
import com.dasi.ppt.agent.domain.shared.enumeration.ErrorCode;
import com.dasi.ppt.agent.domain.shared.gateway.IDesktopGateway;
import com.dasi.ppt.agent.domain.shared.service.DeckService;
import com.dasi.ppt.agent.domain.shared.service.LockService;
import com.dasi.ppt.agent.domain.shared.service.NotifyService;
import com.dasi.ppt.agent.domain.shared.service.PathService;
import com.dasi.ppt.agent.domain.shared.sse.EventPublisher;
import com.dasi.ppt.agent.domain.shared.sse.ProjectChangeArea;
import com.dasi.ppt.agent.domain.shared.util.IdUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.EnumSet;
import java.util.List;
import java.util.function.IntSupplier;
import java.util.function.Supplier;

import static com.dasi.ppt.agent.domain.setting.model.entity.FileOpenSettings.INHERIT_OPEN;
import static com.dasi.ppt.agent.domain.setting.model.entity.FileOpenSettings.SYSTEM_OPEN;
import static com.dasi.ppt.agent.domain.shared.exception.BusinessException.*;

@Service
@RequiredArgsConstructor
public class ProjectService {

    private final IProjectRepository projectRepository;
    private final TransactionTemplate transaction;
    private final EventPublisher eventPublisher;
    private final NotifyService notifyService;
    private final LockService lockService;
    private final DeckService deckService;
    private final PathService pathService;
    private final SettingService settingService;
    private final IDesktopGateway desktopGateway;

    public List<Project> listProjects() {
        return projectRepository.listProjects();
    }

    @Transactional
    public String createProject(Project project) {
        project.setId(IdUtil.genProjectId());
        project.setUpdatedAt(System.currentTimeMillis());
        projectRepository.insertProject(project);
        return project.getId();
    }

    public void updateProject(String projectId, String title) {
        if (projectRepository.hasPendingProjectDeletion(projectId)) {
            throw conflict(ErrorCode.PROJECT_BUSY);
        }
        if (projectRepository.updateProjectTitle(projectId, title, System.currentTimeMillis()) == 0) {
            throw notFound(ErrorCode.PROJECT_NOT_FOUND);
        }
    }

    public void deleteProject(String projectId) {
        List<String> deletedSessionIds;
        synchronized (lockService.projectLock(projectId)) {
            deletedSessionIds = transaction.execute(transactionStatus -> {
                // 1. 检查项目删除暂存目录
                if (projectRepository.hasPendingProjectDeletion(projectId)) {
                    throw conflict(ErrorCode.PROJECT_BUSY);
                }
                // 2. 获取项目下的会话 ID
                List<String> sessionIds = projectRepository.listProjectSessionIds(projectId);
                // 3. 删除项目
                if (projectRepository.deleteProject(projectId) == 0) {
                    throw notFound(ErrorCode.PROJECT_NOT_FOUND);
                }
                return sessionIds;
            });
        }
        // 4. 提交后关闭会话连接
        deletedSessionIds.forEach(eventPublisher::close);
    }

    public void openFile(String projectId, String fileName) {
        // 1. 解析文件打开方式
        FileOpenSettings settings = settingService.getFileOpenSettings();
        String application = fileName.endsWith(".json") ? settings.getJsonOpen() : settings.getHtmlOpen();
        if (INHERIT_OPEN.equals(application)) {
            application = settings.getDefaultOpen();
        }

        // 2. 只允许打开项目根目录中的文稿文件
        Path directory = pathService.projectDirectory(projectId);
        Path document = directory.resolve(fileName);
        try {
            if (!pathService.isProjectFile(directory, document) || !Files.readAttributes(document, BasicFileAttributes.class).isRegularFile()) {
                throw invalid("只能打开项目根目录下的普通文稿文件");
            }
        } catch (NoSuchFileException ex) {
            throw notFound(ErrorCode.FILE_NOT_FOUND);
        } catch (IOException ex) {
            throw failed(ErrorCode.FILE_OPEN_FAILED, ex.getMessage());
        }

        // 3. 调用操作系统打开文件
        desktopGateway.openFile(document, SYSTEM_OPEN.equals(application) ? null : Path.of(application));
    }

    public String saveMeta(String projectId, String baseHash, Meta meta, String runId) {
        return updateProjectContent(projectId, runId, () -> deckService.writeMeta(projectId, baseHash, meta));
    }

    public String saveConstraint(String projectId, String baseHash, Constraint constraint, String runId) {
        return updateProjectContent(projectId, runId, () -> deckService.writeConstraint(projectId, baseHash, constraint));
    }

    public String saveOutline(String projectId, String baseHash, Outline outline, String runId) {
        return updateProjectContent(projectId, runId, () -> deckService.writeOutline(projectId, baseHash, outline));
    }

    public String saveSlideSpec(String projectId, String slideId, String baseHash, Spec spec, String runId) {
        return updateProjectContent(projectId, runId, () -> deckService.writeSpec(projectId, slideId, baseHash, spec));
    }

    public String saveSlideHtml(String projectId, String slideId, String baseHash, String html, String runId) {
        return updateProjectContent(projectId, runId, () -> deckService.writeHtml(projectId, slideId, baseHash, html));
    }

    private String updateProjectContent(String projectId, String runId, Supplier<String> write) {
        String hash;
        synchronized (lockService.projectLock(projectId)) {
            // 1. 人工和工具写入共用项目锁，工具排除所属 Run
            if (projectRepository.hasPendingProjectDeletion(projectId) || projectRepository.isProjectBusy(projectId, runId)) {
                throw conflict(ErrorCode.PROJECT_BUSY);
            }

            // 2. 在锁内复核文件基准、落盘并更新项目时间
            hash = write.get();
            if (projectRepository.updateProjectTime(projectId, System.currentTimeMillis()) == 0) {
                throw notFound(ErrorCode.PROJECT_NOT_FOUND);
            }
        }

        // 3. 释放项目锁后通知各会话
        notifyService.notifyProjectChanged(projectId, ProjectChangeArea.CONTENT);
        return hash;
    }

    public Project getProjectAppearance(String projectId) {
        Project project = projectRepository.findProjectAppearance(projectId);
        if (project == null) {
            throw notFound(ErrorCode.PROJECT_NOT_FOUND);
        }
        return project;
    }

    public byte[] findProjectLogo(String projectId) {
        return projectRepository.findProjectLogo(projectId);
    }

    public void saveProjectTheme(Project project) {
        updateProjectAppearance(project, () -> {
            Boolean themeAvailable = projectRepository.isThemeAvailable(project.getTheme());
            if (themeAvailable == null) {
                throw notFound(ErrorCode.ASSET_NOT_FOUND);
            }
            if (!themeAvailable) {
                throw invalid("需选择已启用且正文有效的主题");
            }
            return projectRepository.updateProjectTheme(project);
        });
    }

    public void saveProjectPositions(Project project) {
        updateProjectAppearance(project, () -> {
            EnumSet<DecorationPosition> occupied = EnumSet.noneOf(DecorationPosition.class);
            for (DecorationPosition decorationPosition : List.of(
                    project.getSlidePaginationPosition(),
                    project.getDeckTitlePosition(),
                    project.getChapterTitlePosition(),
                    project.getLogoPosition())) {
                if (decorationPosition != DecorationPosition.NONE && !occupied.add(decorationPosition)) {
                    throw invalid("显示的装饰位置不能重叠");
                }
            }
            return projectRepository.updateProjectPositions(project);
        });
    }

    public void saveProjectLogo(Project project) {
        updateProjectAppearance(project, () -> projectRepository.updateProjectLogo(project));
    }

    private void updateProjectAppearance(Project project, IntSupplier update) {
        String projectId = project.getId();
        transaction.executeWithoutResult(transactionStatus -> {
            if (projectRepository.hasPendingProjectDeletion(projectId)) {
                throw conflict(ErrorCode.PROJECT_BUSY);
            }
            project.setUpdatedAt(System.currentTimeMillis());
            if (update.getAsInt() == 0) {
                throw notFound(ErrorCode.PROJECT_NOT_FOUND);
            }
        });
        notifyService.notifyProjectChanged(projectId, ProjectChangeArea.APPEARANCE);
    }
}
