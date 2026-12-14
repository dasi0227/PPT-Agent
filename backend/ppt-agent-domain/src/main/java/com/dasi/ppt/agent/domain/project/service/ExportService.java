package com.dasi.ppt.agent.domain.project.service;

import com.dasi.ppt.agent.domain.project.model.entity.Project;
import com.dasi.ppt.agent.domain.project.repository.IProjectRepository;
import com.dasi.ppt.agent.domain.shared.entity.Meta;
import com.dasi.ppt.agent.domain.shared.entity.Outline;
import com.dasi.ppt.agent.domain.shared.enumeration.DecorationPosition;
import com.dasi.ppt.agent.domain.shared.enumeration.DecorationType;
import com.dasi.ppt.agent.domain.shared.enumeration.ErrorCode;
import com.dasi.ppt.agent.domain.shared.enumeration.ExportFormat;
import com.dasi.ppt.agent.domain.shared.gateway.IRenderGateway.ExportRequest.ExportSlide;
import com.dasi.ppt.agent.domain.shared.gateway.IRenderGateway.ExportRequest;
import com.dasi.ppt.agent.domain.shared.gateway.IRenderGateway.ExportResult;
import com.dasi.ppt.agent.domain.shared.gateway.IRenderGateway;
import com.dasi.ppt.agent.domain.shared.service.DeckService;
import com.dasi.ppt.agent.domain.shared.service.LockService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

import static com.dasi.ppt.agent.domain.shared.exception.BusinessException.*;

@Service
@RequiredArgsConstructor
public class ExportService {

    private final IProjectRepository projectRepository;
    private final DeckService deckService;
    private final LockService lockService;
    private final TransactionTemplate transactionTemplate;
    private final IRenderGateway renderGateway;

    public ExportResult exportProject(String projectId, ExportFormat exportFormat) {
        ExportRequest exportRequest;
        synchronized (lockService.projectLock(projectId)) {
            exportRequest = transactionTemplate.execute(transactionStatus -> {
                // 1. 读取项目外观并检查占用状态
                Project project = projectRepository.findProjectAppearance(projectId);
                if (project == null) {
                    throw notFound(ErrorCode.PROJECT_NOT_FOUND);
                }
                if (projectRepository.hasPendingProjectDeletion(projectId) || projectRepository.isProjectBusy(projectId)) {
                    throw conflict(ErrorCode.PROJECT_BUSY);
                }

                // 2. 得到 meta（用于装饰）和 outline（用于页面顺序）
                Meta meta = deckService.readMeta(projectId).getContent();
                Outline outline = deckService.readOutline(projectId).getContent();

                // 3. 得到 slides
                List<ExportSlide> slides = new ArrayList<>();
                if (outline != null) {
                    appendSlides(slides, outline.getPages(), null, projectId);
                    for (Outline.Chapter chapter : outline.getChapters()) {
                        appendSlides(slides, chapter.getPages(), chapter.getTitle(), projectId);
                        for (Outline.Section section : chapter.getSections()) {
                            appendSlides(slides, section.getPages(), chapter.getTitle(), projectId);
                        }
                    }
                }

                // 4. 读取装饰位置和主题样式
                Map<DecorationType, DecorationPosition> positions = new EnumMap<>(DecorationType.class);
                positions.put(DecorationType.SLIDE_PAGINATION, project.getSlidePaginationPosition());
                positions.put(DecorationType.DECK_TITLE, project.getDeckTitlePosition());
                positions.put(DecorationType.CHAPTER_TITLE, project.getChapterTitlePosition());
                positions.put(DecorationType.LOGO, project.getLogoPosition());
                String themeCss = null;
                if (project.getTheme() != null) {
                    themeCss = projectRepository.findThemeCss(project.getTheme());
                    if (themeCss == null) {
                        throw notFound(ErrorCode.ASSET_NOT_FOUND);
                    }
                }

                // 5. 返回完整内存结构
                return ExportRequest.builder()
                        .format(exportFormat)
                        .projectName(project.getTitle())
                        .deckTitle(meta == null ? null : meta.getTitle())
                        .slides(List.copyOf(slides))
                        .themeCss(themeCss)
                        .positions(positions)
                        .logo(project.isLogoPresent() ? projectRepository.findProjectLogo(projectId) : null)
                        .build();
            });
        }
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

    private void appendSlides(List<ExportSlide> slides, List<Outline.Page> pages, String chapterTitle, String projectId) {
        for (Outline.Page page : pages) {
            String slideId = page.getId();
            String html = deckService.readHtml(projectId, slideId).getContent();
            ExportSlide slide = ExportSlide.builder()
                    .slideId(slideId)
                    .title(page.getTitle())
                    .chapterTitle(chapterTitle)
                    .html(html)
                    .build();
            slides.add(slide);
        }
    }
}
