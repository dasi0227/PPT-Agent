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

    /** 获取全部项目的根目录路径。 */
    public Path projectsRoot() {
        return root.resolve("projects");
    }

    /** 获取指定项目的根目录路径。 */
    public Path projectDirectory(String projectId) {
        return projectsRoot().resolve(projectId);
    }

    /** 获取项目删除暂存目录路径。 */
    public Path deletingDirectory(String projectId) {
        return projectsRoot().resolve(DELETING_DIRECTORY_PREFIX + projectId);
    }

    /** 获取项目元信息文件路径。 */
    public Path meta(String projectId) {
        return projectDirectory(projectId).resolve(documentName(FileType.META));
    }

    /** 获取项目约束文件路径。 */
    public Path constraint(String projectId) {
        return projectDirectory(projectId).resolve(documentName(FileType.CONSTRAINT));
    }

    /** 获取项目大纲文件路径。 */
    public Path outline(String projectId) {
        return projectDirectory(projectId).resolve(documentName(FileType.OUTLINE));
    }

    /** 获取指定幻灯片规格文件路径。 */
    public Path slideSpec(String projectId, String slideId) {
        return document(projectId, FileType.SPEC, slideId);
    }

    /** 获取指定幻灯片 HTML 文件路径。 */
    public Path slideHtml(String projectId, String slideId) {
        return document(projectId, FileType.HTML, slideId);
    }

    /** 获取指定类型的文稿文件路径。 */
    public Path document(String projectId, FileType fileType, String slideId) {
        return projectDirectory(projectId).resolve(documentName(fileType, slideId));
    }

    /** 获取项目级文稿的文件名。 */
    public static String documentName(FileType fileType) {
        return switch (fileType) {
            case META -> META_FILE;
            case CONSTRAINT -> CONSTRAINT_FILE;
            case OUTLINE -> OUTLINE_FILE;
            case SPEC, HTML -> throw BusinessException.invalid("获取 " + fileType.getValue() + " 文件名需要页面 ID");
        };
    }

    /** 获取指定类型文稿的文件名。 */
    public static String documentName(FileType fileType, String slideId) {
        return switch (fileType) {
            case SPEC -> slideId + SPEC_SUFFIX;
            case HTML -> slideId + HTML_SUFFIX;
            default -> documentName(fileType);
        };
    }

    /** 获取页面截图文件路径。 */
    public Path screenshot(String projectId, String screenshotId) {
        return projectDirectory(projectId).resolve(SCREENSHOT_DIR).resolve(screenshotId + SCREENSHOT_SUFFIX);
    }

    /** 获取图片附件文件路径。 */
    public Path attachment(String projectId, String attachmentId) {
        return projectDirectory(projectId).resolve(ATTACHMENT_DIR).resolve(attachmentId + ATTACHMENT_SUFFIX);
    }

    /** 获取幻灯片缩略图文件路径。 */
    public Path slideThumbnail(String projectId, String slideId) {
        return projectDirectory(projectId).resolve(THUMBNAIL_DIR).resolve(slideId + THUMBNAIL_SUFFIX);
    }

    /** 判断文件名是否为项目文稿文件。 */
    public static boolean isProjectFile(String fileName) {
        return PROJECT_FILE.matcher(fileName).matches();
    }

    /** 从页面文件名中解析幻灯片 ID。 */
    public String slideIdFromFileName(String fileName) {
        Matcher match = PROJECT_FILE.matcher(fileName);
        return match.matches() ? match.group(1) : null;
    }

    /** 从删除暂存目录名中解析项目 ID。 */
    public String projectIdFromDeletingDirectory(String directoryName) {
        if (!directoryName.startsWith(DELETING_DIRECTORY_PREFIX)) return null;
        String projectId = directoryName.substring(DELETING_DIRECTORY_PREFIX.length());
        if (projectId.isEmpty() || projectId.equals(".") || projectId.equals("..")) {
            return null;
        }
        return projectId;
    }
}
