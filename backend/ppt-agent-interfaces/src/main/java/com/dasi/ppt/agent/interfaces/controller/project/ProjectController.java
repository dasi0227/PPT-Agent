package com.dasi.ppt.agent.interfaces.controller.project;

import com.dasi.ppt.agent.domain.project.service.ProjectService;
import com.dasi.ppt.agent.domain.shared.service.DeckService;
import com.dasi.ppt.agent.interfaces.controller.IdVo;
import com.dasi.ppt.agent.interfaces.controller.project.dto.CreateProjectDto;
import com.dasi.ppt.agent.interfaces.controller.project.dto.DeleteProjectDto;
import com.dasi.ppt.agent.interfaces.controller.project.dto.DeleteProjectLogoDto;
import com.dasi.ppt.agent.interfaces.controller.project.dto.SaveConstraintDto;
import com.dasi.ppt.agent.interfaces.controller.project.dto.SaveMetaDto;
import com.dasi.ppt.agent.interfaces.controller.project.dto.SaveOutlineDto;
import com.dasi.ppt.agent.interfaces.controller.project.dto.SaveProjectLogoDto;
import com.dasi.ppt.agent.interfaces.controller.project.dto.SaveProjectPositionsDto;
import com.dasi.ppt.agent.interfaces.controller.project.dto.SaveProjectThemeDto;
import com.dasi.ppt.agent.interfaces.controller.project.dto.SaveHtmlDto;
import com.dasi.ppt.agent.interfaces.controller.project.dto.SaveSpecDto;
import com.dasi.ppt.agent.interfaces.controller.project.dto.UpdateProjectDto;
import com.dasi.ppt.agent.interfaces.controller.project.vo.ContentHashVo;
import com.dasi.ppt.agent.interfaces.controller.project.vo.DeckInfoVo;
import com.dasi.ppt.agent.interfaces.controller.project.vo.ProjectAppearanceVo;
import com.dasi.ppt.agent.interfaces.controller.project.vo.ProjectInfoVo;
import com.dasi.ppt.agent.interfaces.controller.project.vo.ProjectListVo;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.util.DigestUtils;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import java.io.IOException;

@RestController
@RequiredArgsConstructor
public class ProjectController {

    private final ProjectService projectService;
    private final DeckService deckService;

    @GetMapping("/projects")
    public ProjectListVo listProjects() {
        return ProjectListVo.builder()
                .items(projectService.listProjects()
                        .stream()
                        .map(ProjectInfoVo::toVo)
                        .toList())
                .build();
    }

    @GetMapping("/projects/{projectId:[a-zA-Z0-9_-]+}")
    public DeckInfoVo readDeck(@PathVariable String projectId) {
        return DeckInfoVo.toVo(deckService.readDeck(projectId));
    }

    @PostMapping("/projects/create")
    public IdVo createProject(@Valid @RequestBody CreateProjectDto request) {
        return IdVo.builder()
                .id(projectService.createProject(request.toEntity()))
                .build();
    }

    @PostMapping("/projects/update")
    public void updateProject(@Valid @RequestBody UpdateProjectDto request) {
        projectService.updateProject(request.getProjectId(), request.getTitle());
    }

    @PostMapping("/projects/delete")
    public void deleteProject(@Valid @RequestBody DeleteProjectDto request) {
        projectService.deleteProject(request.getProjectId());
    }

    @GetMapping("/projects/{projectId}/appearance")
    public ProjectAppearanceVo getProjectAppearance(@PathVariable String projectId) {
        return ProjectAppearanceVo.toVo(projectService.getProjectAppearance(projectId));
    }

    @PostMapping("/projects/theme/save")
    public void saveProjectTheme(@Valid @RequestBody SaveProjectThemeDto request) {
        projectService.saveProjectTheme(request.toEntity());
    }

    @PostMapping("/projects/positions/save")
    public void saveProjectPositions(@Valid @RequestBody SaveProjectPositionsDto request) {
        projectService.saveProjectPositions(request.toEntity());
    }

    @GetMapping("/projects/{projectId}/logo")
    public ResponseEntity<byte[]> getProjectLogo(@PathVariable String projectId) {
        byte[] bytes = projectService.findProjectLogo(projectId);
        if (bytes == null) {
            return ResponseEntity.notFound().build();
        }
        return ResponseEntity.ok()
                .contentType(MediaType.IMAGE_PNG)
                .cacheControl(CacheControl.noCache().cachePrivate())
                .eTag(DigestUtils.md5DigestAsHex(bytes))
                .body(bytes);
    }

    @PostMapping(value = "/projects/logo/save", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public void saveProjectLogo(@Valid @ModelAttribute SaveProjectLogoDto request) throws IOException {
        projectService.saveProjectLogo(request.toEntity());
    }

    @PostMapping("/projects/logo/delete")
    public void deleteProjectLogo(@Valid @RequestBody DeleteProjectLogoDto request) {
        projectService.saveProjectLogo(request.toEntity());
    }

    @PostMapping("/projects/meta/save")
    public ContentHashVo saveMeta(@Valid @RequestBody SaveMetaDto request) {
        return ContentHashVo.builder()
                .hash(projectService.saveMeta(request.getProjectId(), request.getBaseHash(), request.getMeta(), null).getHash())
                .build();
    }

    @PostMapping("/projects/outline/save")
    public ContentHashVo saveOutline(@Valid @RequestBody SaveOutlineDto request) {
        return ContentHashVo.builder()
                .hash(projectService.saveOutline(request.getProjectId(), request.getBaseHash(), request.getOutline(), null).getHash())
                .build();
    }

    @PostMapping("/projects/constraint/save")
    public ContentHashVo saveConstraint(@Valid @RequestBody SaveConstraintDto request) {
        return ContentHashVo.builder()
                .hash(projectService.saveConstraint(request.getProjectId(), request.getBaseHash(), request.getConstraint(), null).getHash())
                .build();
    }

    @PostMapping("/slides/spec/save")
    public ContentHashVo saveSpec(@Valid @RequestBody SaveSpecDto request) {
        return ContentHashVo.builder()
                .hash(projectService.saveSpec(request.getProjectId(), request.getSlideId(), request.getBaseHash(), request.getSpec(), null).getHash())
                .build();
    }

    @PostMapping("/slides/html/save")
    public ContentHashVo saveHtml(@Valid @RequestBody SaveHtmlDto request) {
        return ContentHashVo.builder()
                .hash(projectService.saveHtml(request.getProjectId(), request.getSlideId(), request.getBaseHash(), request.getHtml(), null).getHash())
                .build();
    }
}
