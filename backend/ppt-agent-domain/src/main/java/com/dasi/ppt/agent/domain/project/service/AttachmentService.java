package com.dasi.ppt.agent.domain.project.service;

import com.dasi.ppt.agent.domain.project.repository.IProjectRepository;
import com.dasi.ppt.agent.domain.shared.enumeration.ErrorCode;
import com.dasi.ppt.agent.domain.shared.gateway.IFileGateway;
import com.dasi.ppt.agent.domain.shared.service.ImageService;
import com.dasi.ppt.agent.domain.shared.service.LockService;
import com.dasi.ppt.agent.domain.shared.service.PathService;
import com.dasi.ppt.agent.domain.shared.util.IdUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import static com.dasi.ppt.agent.domain.shared.exception.BusinessException.fail;

@Service
@RequiredArgsConstructor
public class AttachmentService {

    private final IFileGateway fileGateway;
    private final PathService pathService;
    private final LockService lockService;
    private final IProjectRepository projectRepository;
    private final ImageService imageService;

    /** 读取项目附件。 */
    public byte[] readAttachment(String projectId, String attachmentId) {
        return imageService.readAttachment(projectId, attachmentId);
    }

    /** 上传项目图片附件并返回附件 ID。 */
    public String uploadAttachment(String projectId, byte[] png) {
        return lockService.withProjectLock(projectId, () -> {
            if (projectRepository.hasPendingProjectDeletion(projectId)) {
                throw fail(ErrorCode.PROJECT_BUSY);
            }
            String attachmentId = IdUtil.genAttachmentId();
            fileGateway.createFile(pathService.attachment(projectId, attachmentId), png);
            return attachmentId;
        });
    }
}
