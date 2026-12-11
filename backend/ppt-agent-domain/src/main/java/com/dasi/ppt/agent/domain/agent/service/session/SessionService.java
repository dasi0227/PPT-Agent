package com.dasi.ppt.agent.domain.agent.service.session;

import com.dasi.ppt.agent.domain.agent.model.entity.Session;
import com.dasi.ppt.agent.domain.agent.repository.IAgentRepository;
import com.dasi.ppt.agent.domain.project.repository.IProjectRepository;
import com.dasi.ppt.agent.domain.shared.service.LockService;
import com.dasi.ppt.agent.domain.shared.enumeration.ErrorCode;
import com.dasi.ppt.agent.domain.shared.service.NotifyService;
import com.dasi.ppt.agent.domain.shared.enumeration.ProjectChangeArea;
import com.dasi.ppt.agent.domain.shared.util.IdUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.List;

import static com.dasi.ppt.agent.domain.shared.exception.BusinessException.conflict;
import static com.dasi.ppt.agent.domain.shared.exception.BusinessException.notFound;

@Service
@RequiredArgsConstructor
public class SessionService {

    private final IAgentRepository agentRepository;
    private final TransactionTemplate transaction;
    private final IProjectRepository projectRepository;
    private final LockService lockService;
    private final NotifyService notifyService;

    @Transactional(readOnly = true)
    public List<Session> listProjectSessions(String projectId) {
        if (!projectRepository.existsProject(projectId)) {
            throw notFound(ErrorCode.PROJECT_NOT_FOUND);
        }
        return agentRepository.listProjectSessions(projectId);
    }

    public String createSession(Session session) {
        String projectId = session.getProjectId();
        synchronized (lockService.projectLock(projectId)) {
            transaction.executeWithoutResult(transactionStatus -> {
                if (!projectRepository.existsProject(projectId)) {
                    throw notFound(ErrorCode.PROJECT_NOT_FOUND);
                }
                if (projectRepository.hasPendingFileOperation(projectId)) {
                    throw conflict(ErrorCode.PROJECT_BUSY);
                }
                session.setId(IdUtil.genSessionId());
                if (session.getTitle() == null) {
                    session.setTitle("新会话");
                }
                session.setUpdatedAt(System.currentTimeMillis());
                agentRepository.insertSession(session);
            });
            notifyService.notifyProjectChanged(projectId, ProjectChangeArea.SESSIONS);
            return session.getId();
        }
    }

    public void updateSession(String sessionId, String title, Long expectedRevision) {
        String projectId = agentRepository.findProjectId(sessionId);
        if (projectId == null) {
            throw notFound(ErrorCode.SESSION_NOT_FOUND);
        }
        synchronized (lockService.projectLock(projectId)) {
            transaction.executeWithoutResult(transactionStatus -> {
                Session session = agentRepository.findSession(sessionId);
                if (session == null) {
                    throw notFound(ErrorCode.SESSION_NOT_FOUND);
                }
                if (projectRepository.hasPendingFileOperation(projectId)) {
                    throw conflict(ErrorCode.PROJECT_BUSY);
                }
                long revision = session.getRevision();
                if (expectedRevision != null && expectedRevision != revision) {
                    throw conflict(ErrorCode.STALE_REVISION);
                }

                String normalizedTitle = title.strip();
                boolean titleChanged = !normalizedTitle.equals(session.getTitle().strip());
                agentRepository.updateSessionTitle(sessionId, titleChanged ? normalizedTitle : session.getTitle(), System.currentTimeMillis());
            });
            notifyService.notifyProjectChanged(projectId, ProjectChangeArea.SESSIONS);
        }
    }
}
