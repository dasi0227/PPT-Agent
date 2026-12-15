package com.dasi.ppt.agent.domain.project.repository;

import com.dasi.ppt.agent.domain.shared.entity.Appearance;
import com.dasi.ppt.agent.domain.shared.entity.Session;
import com.dasi.ppt.agent.domain.project.model.entity.Project;

import java.util.List;

public interface IProjectRepository {

    /** 查询全部项目。 */
    List<Project> listProjects();

    /** 新增项目。 */
    void insertProject(Project project);

    /** 更新项目标题。 */
    int updateProjectTitle(String projectId, String title, long updatedAt);

    /** 按 ID 查询会话。 */
    Session findSession(String sessionId);

    /** 查询项目下的全部会话。 */
    List<Session> listProjectSessions(String projectId);

    /** 新增会话。 */
    int insertSession(Session session);

    /** 更新会话标题。 */
    void updateSessionTitle(String sessionId, String title, long updatedAt);

    /** 删除项目。 */
    int deleteProject(String projectId);

    /** 判断项目是否存在待完成的删除操作。 */
    boolean hasPendingProjectDeletion(String projectId);

    /** 判断项目是否存在进行中的文稿操作。 */
    default boolean isProjectBusy(String projectId) {
        return isProjectBusy(projectId, null);
    }

    /** 判断项目是否存在除指定运行外进行中的文稿操作。 */
    boolean isProjectBusy(String projectId, String excludeRunId);

    /** 查询项目名称。 */
    String findProjectTitle(String projectId);

    /** 查询项目的外观配置。 */
    Project findProjectAppearance(String projectId);

    /** 查询项目渲染外观。 */
    Appearance findRenderAppearance(String projectId);

    /** 判断主题资产是否可用。 */
    Boolean isThemeAvailable(String themeId);

    /** 更新项目的主题配置。 */
    int updateProjectTheme(Project project);

    /** 更新项目的装饰元素位置。 */
    int updateProjectPositions(Project project);

    /** 查询项目的 Logo 图片内容。 */
    byte[] findProjectLogo(String projectId);

    /** 更新项目的 Logo 图片。 */
    int updateProjectLogo(Project project);

    /** 更新项目的修改时间。 */
    int updateProjectTime(String projectId, long updatedAt);
}
