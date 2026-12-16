package com.dasi.ppt.agent.domain.agent.service.tool;

import com.dasi.ppt.agent.domain.agent.repository.IAgentRepository;
import com.dasi.ppt.agent.domain.agent.service.run.entity.RunInfo;
import com.dasi.ppt.agent.domain.agent.service.run.entity.RunState;
import com.dasi.ppt.agent.domain.agent.service.tool.Tool.ToolRequest;
import com.dasi.ppt.agent.domain.agent.service.tool.Tool.ToolResponse;
import com.dasi.ppt.agent.domain.agent.service.tool.enumeration.ToolError;
import com.dasi.ppt.agent.domain.agent.service.tool.enumeration.ToolStatus;
import com.dasi.ppt.agent.domain.agent.service.tool.enumeration.ToolType;
import com.dasi.ppt.agent.domain.shared.enumeration.MessageType;
import com.dasi.ppt.agent.domain.shared.enumeration.SessionChangeArea;
import com.dasi.ppt.agent.domain.shared.event.EventPublisher;
import com.dasi.ppt.agent.domain.shared.event.impl.RunChanged;
import com.dasi.ppt.agent.domain.shared.event.impl.SessionChanged;
import com.dasi.ppt.agent.domain.shared.service.ThreadService;
import com.networknt.schema.Error;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.RequiredArgsConstructor;
import org.springframework.ai.chat.messages.AssistantMessage.ToolCall;
import org.springframework.ai.chat.messages.part.MediaPart;
import org.springframework.ai.chat.messages.part.MessagePart;
import org.springframework.ai.chat.messages.part.TextPart;
import org.springframework.core.GenericTypeResolver;
import org.springframework.stereotype.Component;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CancellationException;

@Component
@RequiredArgsConstructor
public class ToolExecutor {

    private final Map<String, Tool<?>> tools;
    private final ToolRegistry toolRegistry;
    private final IAgentRepository agentRepository;
    private final ObjectMapper objectMapper;
    private final EventPublisher eventPublisher;
    private final ThreadService threadService;

    @Getter
    @Builder
    @AllArgsConstructor
    @NoArgsConstructor
    public static class ToolContext {
        private ToolCall toolCall;
        private RunState runState;
        private Set<ToolType> visibleTools;
    }

    @Getter
    @Builder
    @AllArgsConstructor
    @NoArgsConstructor
    public static class ToolResult {
        private boolean success;
        private List<MessagePart> messages;
    }

    /** 校验并执行单次工具调用。 */
    public ToolResult execute(ToolContext toolContext) {
        // 1. 已取消的 Run 不再登记调用，调用 ID 必须非空且在当前 Run 内唯一
        threadService.checkCancelled();
        ToolCall toolCall = toolContext.getToolCall();
        String toolCallId = toolCall.id();
        RunInfo runInfo = toolContext.getRunState().getRunInfo();
        if (toolCallId.isBlank()) {
            throw new IllegalStateException("模型返回的工具调用缺少 ID");
        }
        if (agentRepository.findToolMessage(runInfo.getId(), toolCallId, MessageType.TOOL_CALL) != null) {
            throw new IllegalStateException("当前 Run 内工具调用 ID 重复：" + toolCallId);
        }

        // 2. 落库并推送 TOOL_CALL
        String callJson = objectMapper.createObjectNode()
                .put("name", toolCall.name())
                .put("arguments", toolCall.arguments())
                .toString();
        appendToolMessage(runInfo, toolCallId, MessageType.TOOL_CALL, callJson);

        // 3.1 仅允许调用已注册实现且本轮可见的工具
        ToolResponse toolResponse = null;
        Tool<ToolRequest> tool = (Tool<ToolRequest>) tools.get(toolCall.name());
        ToolType toolType = null;
        if (tool == null) {
            toolResponse = ToolResponse.builder()
                    .toolStatus(ToolStatus.FAILED)
                    .toolError(ToolError.TOOL_CALL_INVALID)
                    .reason("未找到名为 " + toolCall.name() + " 的工具。")
                    .correction("请核对工具名的拼写和大小写，使用本轮工具列表中的完整名称。")
                    .build();
        } else {
            toolType = ToolType.fromValue(toolCall.name());
            if (!toolContext.getVisibleTools().contains(toolType)) {
                toolResponse = ToolResponse.builder()
                        .toolStatus(ToolStatus.FAILED)
                        .toolError(ToolError.TOOL_CALL_INVALID)
                        .reason("本轮未开放工具 " + toolCall.name() + "。")
                        .correction("请改用本轮可用的工具，或根据已有信息继续处理。")
                        .build();
            }
        }

        // 3.2 参数格式正确
        JsonNode arguments = null;
        if (toolResponse == null) {
            try {
                arguments = objectMapper.reader()
                        .with(DeserializationFeature.FAIL_ON_TRAILING_TOKENS)
                        .readTree(toolCall.arguments());
            } catch (JacksonException ignored) {
                toolResponse = ToolResponse.builder()
                        .toolStatus(ToolStatus.FAILED)
                        .toolError(ToolError.TOOL_ARGUMENT_INVALID)
                        .reason("无法将 " + toolCall.name() + " 的参数解析为单个 JSON 对象。")
                        .correction("请用双引号包裹字段名和字符串值，仅提交一个完整的 JSON 对象，移除代码围栏和额外文本。")
                        .build();
            }
        }

        // 3.3 参数内容正确
        if (toolResponse == null) {
            List<Error> errors = toolRegistry.getToolSchema(toolType).validate(arguments);
            if (!errors.isEmpty()) {
                toolResponse = ToolResponse.builder()
                        .toolStatus(ToolStatus.FAILED)
                        .toolError(ToolError.TOOL_ARGUMENT_INVALID)
                        .reason(errors.get(0).toString())
                        .correction("请按 " + toolCall.name() + " 的参数定义修正校验提示中的问题，重新提交完整参数。")
                        .build();
            }
        }

        // 4. 执行工具，取消时先保存配对结果再终止本轮
        if (toolResponse == null) {
            Class<?> requestType = GenericTypeResolver.resolveTypeArgument(tool.getClass(), Tool.class);
            ToolRequest toolRequest = (ToolRequest) objectMapper.treeToValue(arguments, requestType);
            toolRequest.setToolContext(toolContext);
            try {
                toolResponse = tool.execute(toolRequest);
            } catch (CancellationException ex) {
                toolResponse = ToolResponse.builder()
                        .toolStatus(ToolStatus.CANCELLED)
                        .reason("工具执行已取消。")
                        .build();
                appendToolMessage(runInfo, toolCallId, MessageType.TOOL_RESULT, objectMapper.writeValueAsString(toolResponse));
                throw ex;
            }
        }

        // 5. 落库并推送 TOOL_RESULT
        String resultJson = objectMapper.writeValueAsString(toolResponse);
        appendToolMessage(runInfo, toolCallId, MessageType.TOOL_RESULT, resultJson);

        // 6. 先返回响应文本，再按需附上媒体
        List<MessagePart> messageParts = new ArrayList<>();
        messageParts.add(TextPart.of(resultJson));
        if (toolResponse.getMedia() != null) {
            messageParts.add(MediaPart.of(toolResponse.getMedia()));
        }
        return ToolResult.builder()
                .success(toolResponse.getToolStatus() == ToolStatus.COMPLETED)
                .messages(List.copyOf(messageParts))
                .build();
    }

    private void appendToolMessage(RunInfo runInfo, String toolCallId, MessageType messageType, String contentJson) {
        int revision = agentRepository.appendToolMessage(runInfo, toolCallId, messageType, contentJson);
        List<SessionChangeArea> areas = List.of(SessionChangeArea.STATE, SessionChangeArea.HISTORY);
        eventPublisher.publishSession(runInfo.getSessionId(), SessionChanged.event(revision, areas));
        eventPublisher.publishSession(runInfo.getSessionId(), RunChanged.event(runInfo.getId()));
    }
}
