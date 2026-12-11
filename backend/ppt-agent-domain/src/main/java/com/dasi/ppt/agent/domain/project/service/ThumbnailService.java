package com.dasi.ppt.agent.domain.project.service;

import com.dasi.ppt.agent.domain.asset.service.AssetService;
import com.dasi.ppt.agent.domain.project.model.entity.Meta;
import com.dasi.ppt.agent.domain.project.model.entity.Outline;
import com.dasi.ppt.agent.domain.project.model.entity.Project;
import com.dasi.ppt.agent.domain.project.model.enumeration.FileType;
import com.dasi.ppt.agent.domain.project.model.enumeration.DecorationPosition;
import com.dasi.ppt.agent.domain.project.model.enumeration.DecorationType;
import com.dasi.ppt.agent.domain.project.repository.IProjectRepository;
import com.dasi.ppt.agent.domain.shared.gateway.IFileGateway;
import com.dasi.ppt.agent.domain.shared.gateway.IRenderGateway;
import com.dasi.ppt.agent.domain.shared.service.PathService;
import com.dasi.ppt.agent.domain.shared.service.LockService;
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

@Slf4j
@Service
@RequiredArgsConstructor
public class ThumbnailService {

    private final IFileGateway fileGateway;
    private final PathService pathService;
    private final IRenderGateway renderGateway;
    private final IProjectRepository projectRepository;
    private final AssetService assetService;
    private final SchemaService schemaService;
    private final TransactionTemplate transactionTemplate;
    private final LockService lockService;
    private final ObjectMapper objectMapper;
    private final Map<String, String> renderHashes = new ConcurrentHashMap<>();

    public byte[] readThumbnail(String projectId, String slideId) {
        // 1. 给 slide 上锁
        synchronized (lockService.slideLock(projectId, slideId)) {
            String cacheKey = projectId + ":" + slideId;
            IRenderGateway.RenderRequest renderRequest;
            String renderHash;
            Path thumbnailPath = pathService.slideThumbnail(projectId, slideId);
            // 2. 读取页面内容，按渲染哈希查找缓存
            synchronized (lockService.projectLock(projectId)) {
                renderRequest = getRenderRequest(projectId, slideId);
                if (renderRequest == null) return null;
                renderHash = HashUtil.contentHash(objectMapper.writeValueAsBytes(renderRequest));
                if (renderHash.equals(renderHashes.get(cacheKey))) {
                    byte[] cached = fileGateway.readFile(thumbnailPath);
                    if (cached != null) return cached;
                }
            }
            // 3. 执行渲染并压缩
            byte[] screenshot = renderGateway.render(renderRequest).getScreenshot();
            byte[] thumbnail = ImageUtil.compressPng(screenshot);

            synchronized (lockService.projectLock(projectId)) {
                // 4. 保存前确保项目还在
                if (!projectRepository.existsProject(projectId)) return null;
                // 5. 覆盖保存缩略图并更新内存哈希
                fileGateway.replaceFile(thumbnailPath, thumbnail);
                renderHashes.put(cacheKey, renderHash);
            }
            return thumbnail;
        }
    }

    private IRenderGateway.RenderRequest getRenderRequest(String projectId, String slideId) {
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
            return IRenderGateway.RenderRequest.builder()
                    .slideId(slideId)
                    .html(new String(html, StandardCharsets.UTF_8))
                    .themeCss(project.getTheme() == null ? null : assetService.getAssetDetail(project.getTheme()).getContent())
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
