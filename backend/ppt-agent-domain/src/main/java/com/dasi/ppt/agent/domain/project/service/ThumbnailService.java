package com.dasi.ppt.agent.domain.project.service;

import com.dasi.ppt.agent.domain.project.repository.IProjectRepository;
import com.dasi.ppt.agent.domain.shared.entity.Appearance;
import com.dasi.ppt.agent.domain.shared.gateway.IFileGateway;
import com.dasi.ppt.agent.domain.shared.gateway.IRenderGateway;
import com.dasi.ppt.agent.domain.shared.gateway.IRenderGateway.RenderRequest;
import com.dasi.ppt.agent.domain.shared.service.LockService;
import com.dasi.ppt.agent.domain.shared.service.PathService;
import com.dasi.ppt.agent.domain.shared.service.RenderService;
import com.dasi.ppt.agent.domain.shared.util.HashUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.ObjectMapper;

import java.nio.file.Path;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Service
@RequiredArgsConstructor
public class ThumbnailService {

    private final IProjectRepository projectRepository;
    private final RenderService renderService;
    private final IRenderGateway renderGateway;
    private final IFileGateway fileGateway;
    private final PathService pathService;
    private final LockService lockService;
    private final TransactionTemplate transactionTemplate;
    private final ObjectMapper objectMapper;
    private final Map<String, String> renderHashes = new ConcurrentHashMap<>();

    /** 获取幻灯片的 WebP 缩略图。 */
    public byte[] getThumbnail(String projectId, String slideId) {
        // 1. 读取页面内容，按渲染哈希查找缓存
        String cacheKey = projectId + ":" + slideId;
        Path thumbnailPath = pathService.slideThumbnail(projectId, slideId);
        RenderRequest renderRequest;
        synchronized (lockService.projectLock(projectId)) {
            renderRequest = transactionTemplate.execute(transactionStatus -> {
                Appearance appearance = projectRepository.findRenderAppearance(projectId);
                return renderService.getRenderRequest(projectId, slideId, appearance);
            });
        }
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
}
