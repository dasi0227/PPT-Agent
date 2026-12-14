package com.dasi.ppt.agent.domain.project.service;

import com.dasi.ppt.agent.domain.project.repository.IProjectRepository;
import com.dasi.ppt.agent.domain.shared.enumeration.ErrorCode;
import com.dasi.ppt.agent.domain.shared.gateway.IFileGateway;
import com.dasi.ppt.agent.domain.shared.service.PathService;
import com.dasi.ppt.agent.domain.shared.util.IdUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import static com.dasi.ppt.agent.domain.shared.exception.BusinessException.conflict;
import static com.dasi.ppt.agent.domain.shared.exception.BusinessException.notFound;

@Service
@RequiredArgsConstructor
public class AttachmentService {

    private final IFileGateway fileGateway;
    private final PathService pathService;
    private final IProjectRepository projectRepository;

    public byte[] readAttachment(String projectId, String attachmentId) {
        if (!projectRepository.existsProject(projectId)) return null;
        return fileGateway.readFile(pathService.attachment(projectId, attachmentId));
    }

    public String uploadAttachment(String projectId, byte[] png) {
        if (!projectRepository.existsProject(projectId)) {
            throw notFound(ErrorCode.PROJECT_NOT_FOUND);
        }
        if (projectRepository.hasPendingFileOperation(projectId)) {
            throw conflict(ErrorCode.PROJECT_BUSY);
        }
        String attachmentId = IdUtil.genAttachmentId();
        fileGateway.createFile(pathService.attachment(projectId, attachmentId), png);
        return attachmentId;
    }
}
