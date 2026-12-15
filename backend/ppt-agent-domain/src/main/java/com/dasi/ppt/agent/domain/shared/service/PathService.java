package com.dasi.ppt.agent.domain.shared.service;

import com.dasi.ppt.agent.domain.shared.enumeration.FileType;
import com.dasi.ppt.agent.domain.shared.exception.BusinessException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.nio.file.Path;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Component
public class PathService {

    private static final String META_FILE = ".meta.json";
    private static final String CONSTRAINT_FILE = ".constraint.json";
    private static final String OUTLINE_FILE = ".outline.json";

    private static final String SPEC_SUFFIX = ".json";
    private static final String HTML_SUFFIX = ".html";
    private static final String ATTACHMENT_SUFFIX = ".png";
    private static final String SCREENSHOT_SUFFIX = ".png";
    private static final String THUMBNAIL_SUFFIX = ".webp";

    private static final String RUNTIME_DIR = ".runtime/";
    private static final String ATTACHMENT_DIR = RUNTIME_DIR + "attachments/";
    private static final String SCREENSHOT_DIR = RUNTIME_DIR + "screenshots/";
    private static final String THUMBNAIL_DIR = RUNTIME_DIR + "thumbnails/";

    private static final String DELETING_DIRECTORY_PREFIX = ".deleting-";

    private static final Pattern PROJECT_FILE = Pattern.compile("\\.(?:meta|constraint|outline)\\.json|(sli_[A-Za-z0-9_-]+)\\.(?:json|html)");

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
        return projectDirectory(projectId).resolve(documentName(FileType.META));
    }

    public Path constraint(String projectId) {
        return projectDirectory(projectId).resolve(documentName(FileType.CONSTRAINT));
    }

    public Path outline(String projectId) {
        return projectDirectory(projectId).resolve(documentName(FileType.OUTLINE));
    }

    public Path slideSpec(String projectId, String slideId) {
        return document(projectId, FileType.SPEC, slideId);
    }

    public Path slideHtml(String projectId, String slideId) {
        return document(projectId, FileType.HTML, slideId);
    }

    public Path document(String projectId, FileType fileType, String slideId) {
        return projectDirectory(projectId).resolve(documentName(fileType, slideId));
    }

    public static String documentName(FileType fileType) {
        return switch (fileType) {
            case META -> META_FILE;
            case CONSTRAINT -> CONSTRAINT_FILE;
            case OUTLINE -> OUTLINE_FILE;
            case SPEC, HTML -> throw BusinessException.invalid("获取 " + fileType.getValue() + " 文件名需要页面 ID");
        };
    }

    public static String documentName(FileType fileType, String slideId) {
        return switch (fileType) {
            case SPEC -> slideId + SPEC_SUFFIX;
            case HTML -> slideId + HTML_SUFFIX;
            default -> documentName(fileType);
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

    public static boolean isProjectFile(String fileName) {
        return PROJECT_FILE.matcher(fileName).matches();
    }

    public String slideIdFromFileName(String fileName) {
        Matcher match = PROJECT_FILE.matcher(fileName);
        return match.matches() ? match.group(1) : null;
    }

    public String projectIdFromDeletingDirectory(String directoryName) {
        if (!directoryName.startsWith(DELETING_DIRECTORY_PREFIX)) return null;
        String projectId = directoryName.substring(DELETING_DIRECTORY_PREFIX.length());
        if (projectId.isEmpty() || projectId.equals(".") || projectId.equals("..")) {
            return null;
        }
        return projectId;
    }
}
