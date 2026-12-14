package com.dasi.ppt.agent.domain.project.repository;

import com.dasi.ppt.agent.domain.agent.model.entity.Session;
import com.dasi.ppt.agent.domain.project.model.entity.Project;

import java.util.List;

public interface IProjectRepository {

    List<Project> listProjects();

    void insertProject(Project project);

    int updateProjectTitle(String projectId, String title, long updatedAt);

    List<String> listProjectSessionIds(String projectId);

    Session findSession(String sessionId);

    List<Session> listProjectSessions(String projectId);

    int insertSession(Session session);

    void updateSessionTitle(String sessionId, String title, long updatedAt);

    int deleteProject(String projectId);

    boolean hasPendingProjectDeletion(String projectId);

    default boolean isProjectBusy(String projectId) {
        return isProjectBusy(projectId, null);
    }

    boolean isProjectBusy(String projectId, String excludeRunId);

    Project findProjectAppearance(String projectId);

    Boolean isThemeAvailable(String themeId);

    String findThemeCss(String themeId);

    int updateProjectTheme(Project project);

    int updateProjectPositions(Project project);

    byte[] findProjectLogo(String projectId);

    int updateProjectLogo(Project project);

    int updateProjectTime(String projectId, long updatedAt);
}
