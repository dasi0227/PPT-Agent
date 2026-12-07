package com.dasi.ppt.agent.domain.shared.service;

import com.dasi.ppt.agent.domain.project.model.enumeration.DeckFileType;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.nio.file.Path;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static com.dasi.ppt.agent.domain.shared.constant.SystemConstant.ATTACHMENT_DIR;
import static com.dasi.ppt.agent.domain.shared.constant.SystemConstant.ATTACHMENT_SUFFIX;
import static com.dasi.ppt.agent.domain.shared.constant.SystemConstant.CONSTRAINT_FILE;
import static com.dasi.ppt.agent.domain.shared.constant.SystemConstant.HTML_SUFFIX;
import static com.dasi.ppt.agent.domain.shared.constant.SystemConstant.META_FILE;
import static com.dasi.ppt.agent.domain.shared.constant.SystemConstant.OUTLINE_FILE;
import static com.dasi.ppt.agent.domain.shared.constant.SystemConstant.PROJECT_FILE;
import static com.dasi.ppt.agent.domain.shared.constant.SystemConstant.SCREENSHOT_DIR;
import static com.dasi.ppt.agent.domain.shared.constant.SystemConstant.SCREENSHOT_SUFFIX;
import static com.dasi.ppt.agent.domain.shared.constant.SystemConstant.SPEC_SUFFIX;
import static com.dasi.ppt.agent.domain.shared.constant.SystemConstant.THUMBNAIL_DIR;
import static com.dasi.ppt.agent.domain.shared.constant.SystemConstant.THUMBNAIL_SUFFIX;

@Slf4j
@Component
public class PathService {

    private static final String DELETING_DIRECTORY_PREFIX = ".deleting-";
    private static final Pattern PROJECT_FILE_NAME = Pattern.compile(PROJECT_FILE);

    @Value("${ppt.root}")
    private Path root;

    public Path projectsRoot() {
        return root.resolve("projects");
    }

    public Path projectDirectory(String projectId) {
        return projectsRoot().resolve(projectId);
    }

    public Path deletingDirectory(String projectId) {
        return projectsRoot().resolve(DELETING_DIRECTORY_PREFIX + projectId);
    }

    public Path meta(String projectId) {
        return projectDirectory(projectId).resolve(META_FILE);
    }

    public Path constraint(String projectId) {
        return projectDirectory(projectId).resolve(CONSTRAINT_FILE);
    }

    public Path outline(String projectId) {
        return projectDirectory(projectId).resolve(OUTLINE_FILE);
    }

    public Path slideSpec(String projectId, String slideId) {
        return projectDirectory(projectId).resolve(slideId + SPEC_SUFFIX);
    }

    public Path slideHtml(String projectId, String slideId) {
        return projectDirectory(projectId).resolve(slideId + HTML_SUFFIX);
    }

    public Path document(String projectId, DeckFileType deckFileType, String slideId) {
        return switch (deckFileType) {
            case META -> meta(projectId);
            case CONSTRAINT -> constraint(projectId);
            case OUTLINE -> outline(projectId);
            case SPEC -> slideSpec(projectId, slideId);
            case HTML -> slideHtml(projectId, slideId);
        };
    }

    public Path screenshot(String projectId, String screenshotId) {
        return projectDirectory(projectId).resolve(SCREENSHOT_DIR).resolve(screenshotId + SCREENSHOT_SUFFIX);
    }

    public Path attachment(String projectId, String attachmentId) {
        return projectDirectory(projectId).resolve(ATTACHMENT_DIR).resolve(attachmentId + ATTACHMENT_SUFFIX);
    }

    public Path slideThumbnail(String projectId, String slideId) {
        return projectDirectory(projectId).resolve(THUMBNAIL_DIR).resolve(slideId + THUMBNAIL_SUFFIX);
    }

    public boolean isProjectFile(Path projectDirectory, Path filePath) {
        return projectDirectory.toAbsolutePath().equals(filePath.toAbsolutePath().getParent())
                && PROJECT_FILE_NAME.matcher(filePath.getFileName().toString()).matches();
    }

    public String slideIdFromFileName(String fileName) {
        Matcher match = PROJECT_FILE_NAME.matcher(fileName);
        return match.matches() ? match.group(1) : null;
    }

    public String projectIdFromDeletingDirectory(String directoryName) {
        if (!directoryName.startsWith(DELETING_DIRECTORY_PREFIX)) return null;
        String projectId = directoryName.substring(DELETING_DIRECTORY_PREFIX.length());
        if (projectId.isEmpty() || projectId.equals(".") || projectId.equals("..")) {
            log.warn("跳过无效的项目删除暂存目录：{}", directoryName);
            return null;
        }
        return projectId;
    }
}
