package com.dasi.ppt.agent.infrastructure.persistence.mapper;

import com.dasi.ppt.agent.infrastructure.persistence.po.ProjectPo;
import org.apache.ibatis.annotations.Param;

import java.util.List;

public interface ProjectMapper {

    List<ProjectPo> listProjects();

    ProjectPo findProjectAppearance(String projectId);

    ProjectPo findProjectLogo(String projectId);

    void insertProject(ProjectPo project);

    int updateProjectTitle(@Param("projectId") String projectId, @Param("title") String title, @Param("updatedAt") long updatedAt);

    int updateProjectTheme(ProjectPo project);

    int updateProjectPositions(ProjectPo project);

    int updateProjectLogo(ProjectPo project);

    int deleteProject(String projectId);

    boolean hasActiveDocumentOperation(@Param("projectId") String projectId, @Param("excludeRunId") String excludeRunId);

    int updateProjectTime(@Param("projectId") String projectId, @Param("updatedAt") long updatedAt);
}
