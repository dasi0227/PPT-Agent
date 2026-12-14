package com.dasi.ppt.agent.domain.project.service;

import com.dasi.ppt.agent.domain.project.model.entity.Project;
import com.dasi.ppt.agent.domain.project.repository.IProjectRepository;
import com.dasi.ppt.agent.domain.shared.entity.Appearance;
import com.dasi.ppt.agent.domain.shared.entity.Deck;
import com.dasi.ppt.agent.domain.shared.entity.Meta;
import com.dasi.ppt.agent.domain.shared.entity.Outline;
import com.dasi.ppt.agent.domain.shared.enumeration.DecorationPosition;
import com.dasi.ppt.agent.domain.shared.enumeration.DecorationType;
import com.dasi.ppt.agent.domain.shared.enumeration.ErrorCode;
import com.dasi.ppt.agent.domain.shared.enumeration.ExportFormat;
import com.dasi.ppt.agent.domain.shared.gateway.IFileGateway;
import com.dasi.ppt.agent.domain.shared.gateway.IRenderGateway;
import com.dasi.ppt.agent.domain.shared.gateway.IRenderGateway.ExportRequest;
import com.dasi.ppt.agent.domain.shared.gateway.IRenderGateway.ExportRequest.ExportSlide;
import com.dasi.ppt.agent.domain.shared.gateway.IRenderGateway.ExportResult;
import com.dasi.ppt.agent.domain.shared.gateway.IRenderGateway.RenderRequest;
import com.dasi.ppt.agent.domain.shared.service.DeckService;
import com.dasi.ppt.agent.domain.shared.service.LockService;
import com.dasi.ppt.agent.domain.shared.service.PathService;
import com.dasi.ppt.agent.domain.shared.util.HashUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.ObjectMapper;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import static com.dasi.ppt.agent.domain.shared.exception.BusinessException.fail;
import static com.dasi.ppt.agent.domain.shared.exception.BusinessException.invalid;

@Service
@RequiredArgsConstructor
public class RenderService {

    private final IFileGateway fileGateway;
    private final PathService pathService;
    private final IRenderGateway renderGateway;
    private final IProjectRepository projectRepository;
    private final DeckService deckService;
    private final LockService lockService;
    private final TransactionTemplate transactionTemplate;
    private final ObjectMapper objectMapper;
    private final Map<String, String> renderHashes = new ConcurrentHashMap<>();

    public RenderRequest getRenderRequest(String projectId, String slideId) {
        synchronized (lockService.projectLock(projectId)) {
            return transactionTemplate.execute(transactionStatus -> {
                // 1. 按大纲确定目标页的页码，只读取这一页的 HTML
                Project project = projectRepository.findProjectAppearance(projectId);
                if (project == null) return null;
                Outline outline = deckService.readOutline(projectId).getContent();
                if (outline == null) return null;
                Map<String, String> chapterTitles = outline.chapterTitlesBySlideId();
                int pageNumber = List.copyOf(chapterTitles.keySet()).indexOf(slideId) + 1;
                if (pageNumber == 0) return null;
                String html = deckService.readHtml(projectId, slideId).getContent();
                if (html == null) return null;

                // 2. 结合项目外观和文稿标题组装单页请求
                Meta meta = deckService.readMeta(projectId).getContent();
                return RenderRequest.builder()
                        .slideId(slideId)
                        .html(html)
                        .appearance(getAppearance(project, meta))
                        .chapterTitle(chapterTitles.get(slideId))
                        .pageNumber(pageNumber)
                        .totalPages(chapterTitles.size())
                        .build();
            });
        }
    }

    public List<RenderRequest> getRenderRequests(String projectId, Deck deck) {
        // 1. 复用整稿内容，只为有 HTML 的文稿读取一次项目外观
        List<Deck.Slide> slides = deck.getSlides();
        if (slides.stream().noneMatch(slide -> slide.getHtml().getContent() != null)) return List.of();
        Appearance appearance;
        synchronized (lockService.projectLock(projectId)) {
            appearance = transactionTemplate.execute(transactionStatus -> {
                Project project = projectRepository.findProjectAppearance(projectId);
                return project == null ? null : getAppearance(project, deck.getMeta().getContent());
            });
        }
        if (appearance == null) return List.of();

        // 2. 按页面 ID 取得章标题，跳过缺少 HTML 的页，保留原页码和总页数
        Map<String, String> chapterTitles = deck.getOutline().getContent().chapterTitlesBySlideId();
        List<RenderRequest> requests = new ArrayList<>(slides.size());
        for (int index = 0; index < slides.size(); index++) {
            Deck.Slide slide = slides.get(index);
            String html = slide.getHtml().getContent();
            if (html == null) continue;
            requests.add(RenderRequest.builder()
                    .slideId(slide.getSlideId())
                    .html(html)
                    .appearance(appearance)
                    .chapterTitle(chapterTitles.get(slide.getSlideId()))
                    .pageNumber(index + 1)
                    .totalPages(slides.size())
                    .build());
        }
        return requests;
    }

    public byte[] getThumbnail(String projectId, String slideId) {
        // 1. 读取页面内容，按渲染哈希查找缓存
        String cacheKey = projectId + ":" + slideId;
        Path thumbnailPath = pathService.slideThumbnail(projectId, slideId);
        RenderRequest renderRequest = getRenderRequest(projectId, slideId);
        if (renderRequest == null) return null;
        String renderHash = HashUtil.contentHash(objectMapper.writeValueAsBytes(renderRequest));
        if (renderHash.equals(renderHashes.get(cacheKey))) {
            byte[] cached = fileGateway.readFile(thumbnailPath);
            if (cached != null) return cached;
        }

        // 2. 渲染并压缩
        byte[] screenshot = renderGateway.render(renderRequest).getScreenshot();
        byte[] thumbnail = renderGateway.compress(screenshot);

        // 3. 持项目锁保存缩略图并更新缓存哈希
        synchronized (lockService.projectLock(projectId)) {
            fileGateway.replaceFile(thumbnailPath, thumbnail);
            renderHashes.put(cacheKey, renderHash);
        }
        return thumbnail;
    }

    public ExportResult exportProject(String projectId, ExportFormat exportFormat) {
        ExportRequest exportRequest;
        synchronized (lockService.projectLock(projectId)) {
            exportRequest = transactionTemplate.execute(transactionStatus -> {
                // 1. 读取项目外观并检查占用状态
                Project project = projectRepository.findProjectAppearance(projectId);
                if (project == null) {
                    throw fail(ErrorCode.PROJECT_NOT_FOUND);
                }
                if (projectRepository.hasPendingProjectDeletion(projectId) || projectRepository.isProjectBusy(projectId)) {
                    throw fail(ErrorCode.PROJECT_BUSY);
                }

                // 2. 按大纲顺序读取页面标题、章标题和 HTML
                Meta meta = deckService.readMeta(projectId).getContent();
                Outline outline = deckService.readOutline(projectId).getContent();
                List<ExportSlide> slides = new ArrayList<>();
                if (outline != null) {
                    Map<String, String> pageTitles = outline.pageTitlesBySlideId();
                    Map<String, String> chapterTitles = outline.chapterTitlesBySlideId();
                    for (String slideId : pageTitles.keySet()) {
                        slides.add(ExportSlide.builder()
                                .slideId(slideId)
                                .title(pageTitles.get(slideId))
                                .chapterTitle(chapterTitles.get(slideId))
                                .html(deckService.readHtml(projectId, slideId).getContent())
                                .build());
                    }
                }

                // 3. 组装整稿导出请求
                return ExportRequest.builder()
                        .format(exportFormat)
                        .projectName(project.getTitle())
                        .appearance(getAppearance(project, meta))
                        .slides(List.copyOf(slides))
                        .build();
            });
        }

        // 4. 在项目锁外检查整稿完整性并导出
        if (exportRequest.getSlides().isEmpty()) {
            throw invalid("导出至少需要一页幻灯片");
        }
        for (ExportSlide slide : exportRequest.getSlides()) {
            if (slide.getHtml() == null) {
                throw invalid("幻灯片缺少 HTML：" + slide.getTitle());
            }
        }
        return renderGateway.export(exportRequest);
    }

    private Appearance getAppearance(Project project, Meta meta) {
        Map<DecorationType, DecorationPosition> positions = new EnumMap<>(DecorationType.class);
        positions.put(DecorationType.SLIDE_PAGINATION, project.getSlidePaginationPosition());
        positions.put(DecorationType.DECK_TITLE, project.getDeckTitlePosition());
        positions.put(DecorationType.CHAPTER_TITLE, project.getChapterTitlePosition());
        positions.put(DecorationType.LOGO, project.getLogoPosition());
        String themeCss = null;
        if (project.getTheme() != null) {
            themeCss = projectRepository.findThemeCss(project.getTheme());
            if (themeCss == null) {
                throw fail(ErrorCode.ASSET_NOT_FOUND);
            }
        }
        return Appearance.builder()
                .deckTitle(meta == null ? null : meta.getTitle())
                .themeCss(themeCss)
                .positions(positions)
                .logo(project.isLogoPresent() ? projectRepository.findProjectLogo(project.getId()) : null)
                .build();
    }
}
