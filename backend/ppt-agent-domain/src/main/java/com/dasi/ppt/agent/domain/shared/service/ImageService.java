package com.dasi.ppt.agent.domain.shared.service;

import com.dasi.ppt.agent.domain.shared.entity.Appearance;
import com.dasi.ppt.agent.domain.shared.entity.Deck;
import com.dasi.ppt.agent.domain.shared.entity.Meta;
import com.dasi.ppt.agent.domain.shared.entity.Outline;
import com.dasi.ppt.agent.domain.shared.gateway.IFileGateway;
import com.dasi.ppt.agent.domain.shared.gateway.IRenderGateway.RenderRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class ImageService {

    private final IFileGateway fileGateway;
    private final PathService pathService;
    private final DeckService deckService;

    /** 读取用户上传的图片附件。 */
    public byte[] readAttachment(String projectId, String attachmentId) {
        return fileGateway.readFile(pathService.attachment(projectId, attachmentId));
    }

    /** 读取工具保存的页面截图。 */
    public byte[] readScreenshot(String projectId, String screenshotId) {
        return fileGateway.readFile(pathService.screenshot(projectId, screenshotId));
    }

    /** 组装单页渲染请求。 */
    public RenderRequest getRenderRequest(String projectId, String slideId, Appearance appearance) {
        // 1. 按大纲确定目标页的页码，只读取这一页的 HTML
        if (appearance == null) return null;
        Outline outline = deckService.readOutline(projectId).getValue();
        if (outline == null) return null;
        Map<String, String> chapterTitles = outline.chapterTitlesBySlideId();
        int pageNumber = List.copyOf(chapterTitles.keySet()).indexOf(slideId) + 1;
        if (pageNumber == 0) return null;
        String html = deckService.readHtml(projectId, slideId).getValue();
        if (html == null) return null;

        // 2. 结合项目外观和文稿标题组装单页请求
        Meta meta = deckService.readMeta(projectId).getValue();
        return RenderRequest.builder()
                .slideId(slideId)
                .html(html)
                .deckTitle(meta == null ? null : meta.getTitle())
                .appearance(appearance)
                .chapterTitle(chapterTitles.get(slideId))
                .pageNumber(pageNumber)
                .totalPages(chapterTitles.size())
                .build();
    }

    /** 按大纲页序组装整稿渲染请求。 */
    public List<RenderRequest> getRenderRequests(Deck deck, Appearance appearance) {
        // 1. 复用整稿中的标题、大纲与页面内容
        List<Deck.Slide> slides = deck.getSlides();
        if (appearance == null || slides.isEmpty()) return List.of();
        Meta meta = deck.getMeta().getValue();
        String deckTitle = meta == null ? null : meta.getTitle();
        Map<String, String> chapterTitles = deck.getOutline().getValue().chapterTitlesBySlideId();

        // 2. 跳过缺少 HTML 的页，保留原页码和总页数
        List<RenderRequest> requests = new ArrayList<>(slides.size());
        for (int index = 0; index < slides.size(); index++) {
            Deck.Slide slide = slides.get(index);
            String html = slide.getHtml().getValue();
            if (html == null) continue;
            requests.add(RenderRequest.builder()
                    .slideId(slide.getSlideId())
                    .html(html)
                    .deckTitle(deckTitle)
                    .appearance(appearance)
                    .chapterTitle(chapterTitles.get(slide.getSlideId()))
                    .pageNumber(index + 1)
                    .totalPages(slides.size())
                    .build());
        }
        return requests;
    }
}
