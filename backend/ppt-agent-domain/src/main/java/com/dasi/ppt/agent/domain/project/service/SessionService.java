package com.dasi.ppt.agent.domain.project.service;

import com.dasi.ppt.agent.domain.agent.model.entity.Session;
import com.dasi.ppt.agent.domain.project.repository.IProjectRepository;
import com.dasi.ppt.agent.domain.shared.enumeration.ErrorCode;
import com.dasi.ppt.agent.domain.shared.service.NotifyService;
import com.dasi.ppt.agent.domain.shared.sse.ProjectChangeArea;
import com.dasi.ppt.agent.domain.shared.util.IdUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.List;

import static com.dasi.ppt.agent.domain.shared.exception.BusinessException.conflict;
import static com.dasi.ppt.agent.domain.shared.exception.BusinessException.notFound;

@Service
@RequiredArgsConstructor
public class SessionService {

    private final IProjectRepository projectRepository;
    private final TransactionTemplate transaction;
    private final NotifyService notifyService;

    public List<Session> listProjectSessions(String projectId) {
        if (!projectRepository.existsProject(projectId)) {
            throw notFound(ErrorCode.PROJECT_NOT_FOUND);
        }
        return projectRepository.listProjectSessions(projectId);
    }

    public String createSession(Session session) {
        String projectId = session.getProjectId();
        transaction.executeWithoutResult(transactionStatus -> {
            // 1. 校验项目存在且没有待处理的文件操作
            if (!projectRepository.existsProject(projectId)) {
                throw notFound(ErrorCode.PROJECT_NOT_FOUND);
            }
            if (projectRepository.hasPendingFileOperation(projectId)) {
                throw conflict(ErrorCode.PROJECT_BUSY);
            }

            // 2. 初始化并保存会话
            session.setId(IdUtil.genSessionId());
            if (session.getTitle() == null) {
                session.setTitle("新会话");
            }
            session.setUpdatedAt(System.currentTimeMillis());
            projectRepository.insertSession(session);
        });

        // 3. 提交后通知项目内的会话刷新列表
        notifyService.notifyProjectChanged(projectId, ProjectChangeArea.SESSIONS);
        return session.getId();
    }

    public void updateSession(String sessionId, String title, Long expectedRevision) {
        String projectId = transaction.execute(transactionStatus -> {
            // 1. 校验会话、项目写入状态和预期版本
            Session session = projectRepository.findSession(sessionId);
            if (session == null) {
                throw notFound(ErrorCode.SESSION_NOT_FOUND);
            }
            if (projectRepository.hasPendingFileOperation(session.getProjectId())) {
                throw conflict(ErrorCode.PROJECT_BUSY);
            }
            if (expectedRevision != null && expectedRevision != session.getRevision()) {
                throw conflict(ErrorCode.STALE_REVISION);
            }

            // 2. 标题仅有首尾空白差异时保留原值
            String normalizedTitle = title.strip();
            boolean titleChanged = !normalizedTitle.equals(session.getTitle().strip());
            projectRepository.updateSessionTitle(sessionId, titleChanged ? normalizedTitle : session.getTitle(), System.currentTimeMillis());
            return session.getProjectId();
        });

        // 3. 提交后通知项目内的会话刷新列表
        notifyService.notifyProjectChanged(projectId, ProjectChangeArea.SESSIONS);
    }
}
