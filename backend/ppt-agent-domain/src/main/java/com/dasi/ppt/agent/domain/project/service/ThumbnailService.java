package com.dasi.ppt.agent.domain.project.service;

import com.dasi.ppt.agent.domain.project.model.entity.Meta;
import com.dasi.ppt.agent.domain.project.model.entity.Outline;
import com.dasi.ppt.agent.domain.project.model.entity.Project;
import com.dasi.ppt.agent.domain.shared.enumeration.FileType;
import com.dasi.ppt.agent.domain.shared.enumeration.DecorationPosition;
import com.dasi.ppt.agent.domain.shared.enumeration.DecorationType;
import com.dasi.ppt.agent.domain.shared.enumeration.ErrorCode;
import com.dasi.ppt.agent.domain.project.repository.IProjectRepository;
import com.dasi.ppt.agent.domain.shared.gateway.IFileGateway;
import com.dasi.ppt.agent.domain.shared.gateway.IRenderGateway;
import com.dasi.ppt.agent.domain.shared.service.PathService;
import com.dasi.ppt.agent.domain.shared.service.SchemaService;
import com.dasi.ppt.agent.domain.shared.util.HashUtil;
import com.dasi.ppt.agent.domain.shared.util.ImageUtil;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.ObjectMapper;

import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import static com.dasi.ppt.agent.domain.shared.exception.BusinessException.notFound;

@Slf4j
@Service
@RequiredArgsConstructor
public class ThumbnailService {

    private final IFileGateway fileGateway;
    private final PathService pathService;
    private final IRenderGateway renderGateway;
    private final IProjectRepository projectRepository;
    private final SchemaService schemaService;
    private final TransactionTemplate transactionTemplate;
    private final ObjectMapper objectMapper;
    private final Map<String, String> renderHashes = new ConcurrentHashMap<>();

    public byte[] readThumbnail(String projectId, String slideId) {
        // 1. 读取页面内容，按渲染哈希查找缓存
        String cacheKey = projectId + ":" + slideId;
        Path thumbnailPath = pathService.slideThumbnail(projectId, slideId);
        IRenderGateway.RenderRequest renderRequest = getRenderRequest(projectId, slideId);
        if (renderRequest == null) return null;
        String renderHash = HashUtil.contentHash(objectMapper.writeValueAsBytes(renderRequest));
        if (renderHash.equals(renderHashes.get(cacheKey))) {
            byte[] cached = fileGateway.readFile(thumbnailPath);
            if (cached != null) return cached;
        }

        // 2. 渲染并压缩
        byte[] screenshot = renderGateway.render(renderRequest).getScreenshot();
        byte[] thumbnail = ImageUtil.compressPng(screenshot);

        // 3. 确认项目仍存在，保存缩略图并更新缓存哈希
        if (!projectRepository.existsProject(projectId)) return null;
        fileGateway.replaceFile(thumbnailPath, thumbnail);
        renderHashes.put(cacheKey, renderHash);
        return thumbnail;
    }

    public IRenderGateway.RenderRequest getRenderRequest(String projectId, String slideId) {
        return transactionTemplate.execute(transactionStatus -> {
            Project project = projectRepository.findProjectAppearance(projectId);
            if (project == null) return null;
            byte[] outlineBytes = fileGateway.readFile(pathService.outline(projectId));
            Outline outline = schemaService.decode(FileType.OUTLINE, outlineBytes, Outline.class);
            if (outline == null) return null;
            List<String> slideIds = List.copyOf(outline.slideIds());
            int pageNumber = slideIds.indexOf(slideId) + 1;
            int totalPages = slideIds.size();
            if (pageNumber == 0) return null;
            byte[] html = fileGateway.readFile(pathService.slideHtml(projectId, slideId));
            if (html == null) return null;
            byte[] metaBytes = fileGateway.readFile(pathService.meta(projectId));
            Meta meta = schemaService.decode(FileType.META, metaBytes, Meta.class);
            Map<DecorationType, DecorationPosition> decorations = new EnumMap<>(DecorationType.class);
            decorations.put(DecorationType.SLIDE_PAGINATION, project.getSlidePaginationPosition());
            decorations.put(DecorationType.DECK_TITLE, project.getDeckTitlePosition());
            decorations.put(DecorationType.CHAPTER_TITLE, project.getChapterTitlePosition());
            decorations.put(DecorationType.LOGO, project.getLogoPosition());
            String themeCss = null;
            if (project.getTheme() != null) {
                themeCss = projectRepository.findThemeCss(project.getTheme());
                if (themeCss == null) {
                    throw notFound(ErrorCode.ASSET_NOT_FOUND);
                }
            }
            return IRenderGateway.RenderRequest.builder()
                    .slideId(slideId)
                    .html(new String(html, StandardCharsets.UTF_8))
                    .themeCss(themeCss)
                    .positions(decorations)
                    .deckTitle(meta == null ? null : meta.getTitle())
                    .chapterTitle(outline.findChapterTitle(slideId))
                    .pageNumber(pageNumber)
                    .totalPages(totalPages)
                    .logo(project.isLogoPresent() ? projectRepository.findProjectLogo(projectId) : null)
                    .build();
        });
    }
}
