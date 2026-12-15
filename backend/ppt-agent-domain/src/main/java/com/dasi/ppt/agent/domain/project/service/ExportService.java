package com.dasi.ppt.agent.domain.project.service;

import com.dasi.ppt.agent.domain.project.repository.IProjectRepository;
import com.dasi.ppt.agent.domain.shared.entity.Meta;
import com.dasi.ppt.agent.domain.shared.entity.Outline;
import com.dasi.ppt.agent.domain.shared.enumeration.ErrorCode;
import com.dasi.ppt.agent.domain.shared.enumeration.ExportFormat;
import com.dasi.ppt.agent.domain.shared.gateway.IRenderGateway;
import com.dasi.ppt.agent.domain.shared.gateway.IRenderGateway.ExportRequest;
import com.dasi.ppt.agent.domain.shared.gateway.IRenderGateway.ExportRequest.ExportSlide;
import com.dasi.ppt.agent.domain.shared.gateway.IRenderGateway.ExportResult;
import com.dasi.ppt.agent.domain.shared.service.DeckService;
import com.dasi.ppt.agent.domain.shared.service.LockService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static com.dasi.ppt.agent.domain.shared.exception.BusinessException.fail;
import static com.dasi.ppt.agent.domain.shared.exception.BusinessException.invalid;

@Service
@RequiredArgsConstructor
public class ExportService {

    private final IProjectRepository projectRepository;
    private final DeckService deckService;
    private final LockService lockService;
    private final TransactionTemplate transactionTemplate;
    private final IRenderGateway renderGateway;

    /** 按指定格式导出整份演示文稿。 */
    public ExportResult exportProject(String projectId, ExportFormat exportFormat) {
        ExportRequest exportRequest;
        synchronized (lockService.projectLock(projectId)) {
            exportRequest = transactionTemplate.execute(transactionStatus -> {
                // 1. 读取项目名称并检查占用状态
                String projectName = projectRepository.findProjectTitle(projectId);
                if (projectName == null) {
                    throw fail(ErrorCode.PROJECT_NOT_FOUND);
                }
                if (projectRepository.hasPendingProjectDeletion(projectId) || projectRepository.isProjectBusy(projectId)) {
                    throw fail(ErrorCode.PROJECT_BUSY);
                }

                // 2. 按大纲顺序读取页面标题、章标题和 HTML
                Meta meta = deckService.readMeta(projectId).getValue();
                Outline outline = deckService.readOutline(projectId).getValue();
                List<ExportSlide> slides = new ArrayList<>();
                if (outline != null) {
                    Map<String, String> pageTitles = outline.pageTitlesBySlideId();
                    Map<String, String> chapterTitles = outline.chapterTitlesBySlideId();
                    for (String slideId : pageTitles.keySet()) {
                        slides.add(ExportSlide.builder()
                                .slideId(slideId)
                                .title(pageTitles.get(slideId))
                                .chapterTitle(chapterTitles.get(slideId))
                                .html(deckService.readHtml(projectId, slideId).getValue())
                                .build());
                    }
                }

                // 3. 组装整稿导出请求
                return ExportRequest.builder()
                        .format(exportFormat)
                        .projectName(projectName)
                        .deckTitle(meta == null ? null : meta.getTitle())
                        .appearance(projectRepository.findRenderAppearance(projectId))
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
}
