package com.dasi.ppt.agent.infrastructure.persistence.mapper;

import com.dasi.ppt.agent.infrastructure.persistence.po.ProjectPo;
import org.apache.ibatis.annotations.Param;

import java.util.List;

public interface ProjectMapper {

    /** 查询全部项目。 */
    List<ProjectPo> listProjects();

    /** 查询项目名称。 */
    String findProjectTitle(String projectId);

    /** 查询项目的外观配置。 */
    ProjectPo findProjectAppearance(String projectId);

    /** 查询项目渲染外观。 */
    ProjectPo findRenderAppearance(String projectId);

    /** 查询项目的 Logo 数据。 */
    ProjectPo findProjectLogo(String projectId);

    /** 新增项目。 */
    void insertProject(ProjectPo project);

    /** 更新项目标题。 */
    int updateProjectTitle(@Param("projectId") String projectId, @Param("title") String title, @Param("updatedAt") long updatedAt);

    /** 更新项目的主题配置。 */
    int updateProjectTheme(ProjectPo project);

    /** 更新项目的装饰元素位置。 */
    int updateProjectPositions(ProjectPo project);

    /** 更新项目的 Logo 图片。 */
    int updateProjectLogo(ProjectPo project);

    /** 删除项目。 */
    int deleteProject(String projectId);

    /** 判断项目是否存在进行中的文稿操作。 */
    boolean hasActiveDocumentOperation(@Param("projectId") String projectId, @Param("excludeRunId") String excludeRunId);

    /** 更新项目的修改时间。 */
    int updateProjectTime(@Param("projectId") String projectId, @Param("updatedAt") long updatedAt);
}
