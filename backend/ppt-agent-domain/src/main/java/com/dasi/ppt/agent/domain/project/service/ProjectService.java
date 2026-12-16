package com.dasi.ppt.agent.domain.project.service;

import com.dasi.ppt.agent.domain.project.model.entity.Project;
import com.dasi.ppt.agent.domain.project.repository.IProjectRepository;
import com.dasi.ppt.agent.domain.shared.entity.Constraint;
import com.dasi.ppt.agent.domain.shared.entity.Document;
import com.dasi.ppt.agent.domain.shared.entity.Meta;
import com.dasi.ppt.agent.domain.shared.entity.Outline;
import com.dasi.ppt.agent.domain.shared.entity.Spec;
import com.dasi.ppt.agent.domain.shared.enumeration.DecorationPosition;
import com.dasi.ppt.agent.domain.shared.enumeration.ErrorCode;
import com.dasi.ppt.agent.domain.shared.enumeration.FileType;
import com.dasi.ppt.agent.domain.shared.enumeration.ProjectChangeArea;
import com.dasi.ppt.agent.domain.shared.event.EventPublisher;
import com.dasi.ppt.agent.domain.shared.event.impl.ProjectChanged;
import com.dasi.ppt.agent.domain.shared.service.DeckService;
import com.dasi.ppt.agent.domain.shared.service.LockService;
import com.dasi.ppt.agent.domain.shared.util.IdUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.EnumSet;
import java.util.List;
import java.util.function.IntSupplier;
import java.util.function.Supplier;

import static com.dasi.ppt.agent.domain.shared.exception.BusinessException.*;

@Service
@RequiredArgsConstructor
public class ProjectService {

    private final IProjectRepository projectRepository;
    private final TransactionTemplate transaction;
    private final EventPublisher eventPublisher;
    private final LockService lockService;
    private final DeckService deckService;

    /** 查询全部项目列表。 */
    public List<Project> listProjects() {
        return projectRepository.listProjects();
    }

    /** 创建项目并返回项目 ID。 */
    @Transactional
    public String createProject(Project project) {
        project.setId(IdUtil.genProjectId());
        project.setUpdatedAt(System.currentTimeMillis());
        projectRepository.insertProject(project);
        return project.getId();
    }

    /** 更新项目标题。 */
    public void updateProject(String projectId, String title) {
        if (projectRepository.hasPendingProjectDeletion(projectId)) {
            throw fail(ErrorCode.PROJECT_BUSY);
        }
        if (projectRepository.updateProjectTitle(projectId, title, System.currentTimeMillis()) == 0) {
            throw fail(ErrorCode.PROJECT_NOT_FOUND);
        }
    }

    /** 删除指定项目。 */
    public void deleteProject(String projectId) {
        // 1. 持项目锁完成删除事务
        lockService.withProjectLock(projectId, () -> {
            transaction.executeWithoutResult(transactionStatus -> {
                if (projectRepository.hasPendingProjectDeletion(projectId)) {
                    throw fail(ErrorCode.PROJECT_BUSY);
                }
                if (projectRepository.deleteProject(projectId) == 0) {
                    throw fail(ErrorCode.PROJECT_NOT_FOUND);
                }
            });
        });

        // 2. 提交后关闭项目下的在线连接
        eventPublisher.closeProject(projectId);
    }

    /** 保存项目元信息文档。 */
    public Document<Meta> saveMeta(String projectId, String baseHash, Meta meta, String runId) {
        return updateProjectContent(projectId, runId, () -> {
            deckService.checkBaseHash(projectId, FileType.META, null, baseHash);
            deckService.validateMeta(meta);
            return deckService.writeMeta(projectId, meta);
        });
    }

    /** 保存项目约束文档。 */
    public Document<Constraint> saveConstraint(String projectId, String baseHash, Constraint constraint, String runId) {
        return updateProjectContent(projectId, runId, () -> {
            deckService.checkBaseHash(projectId, FileType.CONSTRAINT, null, baseHash);
            deckService.validateConstraint(constraint);
            return deckService.writeConstraint(projectId, constraint);
        });
    }

    /** 保存项目大纲文档。 */
    public Document<Outline> saveOutline(String projectId, String baseHash, Outline outline, String runId) {
        return updateProjectContent(projectId, runId, () -> {
            // 1. 复核基准和定稿后保存大纲
            deckService.checkBaseHash(projectId, FileType.OUTLINE, null, baseHash);
            deckService.validateOutline(outline);
            Document<Outline> document = deckService.writeOutline(projectId, outline);

            // 2. 仅在大纲落盘成功后清理孤儿页面
            deckService.cleanOrphanSlides(projectId, outline);
            return document;
        });
    }

    /** 保存指定幻灯片的规格文档。 */
    public Document<Spec> saveSpec(String projectId, String slideId, String baseHash, Spec spec, String runId) {
        return updateProjectContent(projectId, runId, () -> {
            deckService.checkBaseHash(projectId, FileType.SPEC, slideId, baseHash);
            deckService.validateSpec(spec);
            deckService.checkSlideExist(projectId, slideId);
            return deckService.writeSpec(projectId, slideId, spec);
        });
    }

    /** 保存指定幻灯片的 HTML 文档。 */
    public Document<String> saveHtml(String projectId, String slideId, String baseHash, String html, String runId) {
        return updateProjectContent(projectId, runId, () -> {
            deckService.checkBaseHash(projectId, FileType.HTML, slideId, baseHash);
            deckService.validateHtml(html);
            deckService.checkSlideExist(projectId, slideId);
            return deckService.writeHtml(projectId, slideId, html);
        });
    }

    private <T> Document<T> updateProjectContent(String projectId, String runId, Supplier<Document<T>> save) {
        Document<T> document = lockService.withProjectLock(projectId, () -> {
            // 1. 人工和工具写入共用项目锁，工具排除所属 Run
            if (projectRepository.hasPendingProjectDeletion(projectId) || projectRepository.isProjectBusy(projectId, runId)) {
                throw fail(ErrorCode.PROJECT_BUSY);
            }

            // 2. 在锁内完成校验和写入，再更新项目时间
            Document<T> savedDocument = save.get();
            if (projectRepository.updateProjectTime(projectId, System.currentTimeMillis()) == 0) {
                throw fail(ErrorCode.PROJECT_NOT_FOUND);
            }
            return savedDocument;
        });

        // 3. 释放项目锁后通知各会话
        eventPublisher.publishProject(projectId, ProjectChanged.event(List.of(ProjectChangeArea.CONTENT)));
        return document;
    }

    /** 查询项目外观配置。 */
    public Project getProjectAppearance(String projectId) {
        Project project = projectRepository.findProjectAppearance(projectId);
        if (project == null) {
            throw fail(ErrorCode.PROJECT_NOT_FOUND);
        }
        return project;
    }

    /** 查询项目 Logo 图片字节。 */
    public byte[] findProjectLogo(String projectId) {
        return projectRepository.findProjectLogo(projectId);
    }

    /** 保存项目主题配置。 */
    public void saveProjectTheme(Project project) {
        updateProjectAppearance(project, () -> {
            Boolean themeAvailable = projectRepository.isThemeAvailable(project.getTheme());
            if (themeAvailable == null) {
                throw fail(ErrorCode.ASSET_NOT_FOUND);
            }
            if (!themeAvailable) {
                throw invalid("需选择已启用且正文有效的主题");
            }
            return projectRepository.updateProjectTheme(project);
        });
    }

    /** 保存项目装饰位置配置。 */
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

    /** 保存项目 Logo 配置。 */
    public void saveProjectLogo(Project project) {
        updateProjectAppearance(project, () -> projectRepository.updateProjectLogo(project));
    }

    private void updateProjectAppearance(Project project, IntSupplier update) {
        String projectId = project.getId();
        transaction.executeWithoutResult(transactionStatus -> {
            if (projectRepository.hasPendingProjectDeletion(projectId)) {
                throw fail(ErrorCode.PROJECT_BUSY);
            }
            project.setUpdatedAt(System.currentTimeMillis());
            if (update.getAsInt() == 0) {
                throw fail(ErrorCode.PROJECT_NOT_FOUND);
            }
        });
        eventPublisher.publishProject(projectId, ProjectChanged.event(List.of(ProjectChangeArea.APPEARANCE)));
    }
}
