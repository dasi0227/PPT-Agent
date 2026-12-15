package com.dasi.ppt.agent.domain.agent.service.context;

import com.dasi.ppt.agent.domain.agent.repository.IAgentRepository;
import com.dasi.ppt.agent.domain.agent.service.input.enumeration.InputReferenceType;
import com.dasi.ppt.agent.domain.agent.service.prompt.impl.GossipPrompt;
import com.dasi.ppt.agent.domain.agent.service.prompt.impl.ModePrompt;
import com.dasi.ppt.agent.domain.agent.service.run.entity.RunInfo;
import com.dasi.ppt.agent.domain.agent.service.run.entity.RunState;
import com.dasi.ppt.agent.domain.asset.service.AssetService;
import com.dasi.ppt.agent.domain.project.repository.IProjectRepository;
import com.dasi.ppt.agent.domain.shared.entity.Session;
import com.dasi.ppt.agent.domain.shared.entity.SessionMessage;
import com.dasi.ppt.agent.domain.shared.enumeration.MessageType;
import com.dasi.ppt.agent.domain.shared.gateway.IFileGateway;
import com.dasi.ppt.agent.domain.shared.service.DeckService;
import com.dasi.ppt.agent.domain.shared.service.PathService;
import lombok.RequiredArgsConstructor;
import org.springframework.ai.chat.messages.Message;
import org.springframework.stereotype.Service;
import tools.jackson.databind.JsonNode;

import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class ContextService {

    private final IAgentRepository agentRepository;
    private final IProjectRepository projectRepository;
    private final IFileGateway fileGateway;
    private final PathService pathService;
    private final DeckService deckService;
    private final AssetService assetService;
    private final ModePrompt modePrompt;
    private final GossipPrompt gossipPrompt;

    /** 组装当前运行模式的模型消息。 */
    public List<Message> assembleMode(RunState runState) {
        // 1. 保留完整分支的消息顺序，首条指令即使已压缩也可定位
        RunInfo runInfo = runState.getRunInfo();
        Session session = projectRepository.findSession(runInfo.getSessionId());
        String projectId = session.getProjectId();
        List<SessionMessage> messages = agentRepository.listMessages(runInfo.getSessionId());

        // 2. 只为本轮仍在上下文中的指令和工具结果加载图片
        for (SessionMessage message : messages) {
            if (message.getContextPosition() == null || !runInfo.getId().equals(message.getRunId())) {
                continue;
            }
            JsonNode content = message.getContent();
            if (message.isAcceptedInstruction()) {
                Map<String, byte[]> images = new HashMap<>();
                for (JsonNode reference : content.path("references")) {
                    if (InputReferenceType.IMAGE.getValue().equals(reference.path("type").asString())) {
                        String attachmentId = reference.required("attachment_id").asString();
                        images.computeIfAbsent(attachmentId, id -> fileGateway.readFile(pathService.attachment(projectId, id)));
                    }
                }
                message.setImages(images);
            } else if (message.getMessageType() == MessageType.TOOL_RESULT && content.hasNonNull("screenshot_id")) {
                String screenshotId = content.required("screenshot_id").asString();
                byte[] screenshot = fileGateway.readFile(pathService.screenshot(projectId, screenshotId));
                message.setImages(Collections.singletonMap(screenshotId, screenshot));
            }
        }

        // 3. 交给模式提示词按消息用途组装
        return modePrompt.assemble(ModePrompt.Input.builder()
                .deck(deckService.readDeck(projectId))
                .plan(session.getPlan())
                .runState(runState)
                .history(messages)
                .build());
    }
}
