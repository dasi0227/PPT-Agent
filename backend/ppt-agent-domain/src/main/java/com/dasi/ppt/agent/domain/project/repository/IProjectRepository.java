package com.dasi.ppt.agent.domain.project.repository;

import com.dasi.ppt.agent.domain.agent.model.entity.Session;
import com.dasi.ppt.agent.domain.project.model.entity.FileChange;
import com.dasi.ppt.agent.domain.project.model.entity.Project;

import java.util.List;

public interface IProjectRepository {

    List<Project> listProjects();

    void insertProject(Project project);

    int updateProjectTitle(String projectId, String title, long updatedAt);

    List<String> listProjectSessionIds(String projectId);

    Session findSession(String sessionId);

    List<Session> listProjectSessions(String projectId);

    void insertSession(Session session);

    void updateSessionTitle(String sessionId, String title, long updatedAt);

    int deleteProject(String projectId);

    boolean hasPendingFileOperation(String projectId);

    default boolean isProjectBusy(String projectId) {
        return isProjectBusy(projectId, null);
    }

    boolean isProjectBusy(String projectId, String excludeRunId);

    boolean existsProject(String projectId);

    Project findProjectAppearance(String projectId);

    /** 资产不存在时返回 null，存在时仅已启用且正文非空白的主题可用。 */
    Boolean isThemeAvailable(String themeId);

    String findThemeCss(String themeId);

    int updateProjectTheme(Project project);

    int updateProjectPositions(Project project);

    byte[] findProjectLogo(String projectId);

    int updateProjectLogo(Project project);

    void commitFiles(String projectId, List<FileChange> fileChanges);
}
