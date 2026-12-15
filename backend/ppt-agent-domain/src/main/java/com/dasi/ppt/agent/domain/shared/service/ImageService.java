package com.dasi.ppt.agent.domain.shared.service;

import com.dasi.ppt.agent.domain.shared.gateway.IFileGateway;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class ImageService {

    private final IFileGateway fileGateway;
    private final PathService pathService;

    /** 读取用户上传的图片附件。 */
    public byte[] readAttachment(String projectId, String attachmentId) {
        return fileGateway.readFile(pathService.attachment(projectId, attachmentId));
    }

    /** 读取工具保存的页面截图。 */
    public byte[] readScreenshot(String projectId, String screenshotId) {
        return fileGateway.readFile(pathService.screenshot(projectId, screenshotId));
    }
}
