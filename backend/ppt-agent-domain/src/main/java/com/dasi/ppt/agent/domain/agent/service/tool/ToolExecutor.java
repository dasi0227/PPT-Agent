package com.dasi.ppt.agent.domain.agent.service.tool;

import com.dasi.ppt.agent.domain.agent.service.run.entity.RunInfo;
import com.dasi.ppt.agent.domain.agent.model.enumeration.MessageType;
import com.dasi.ppt.agent.domain.agent.repository.IAgentRepository;
import com.dasi.ppt.agent.domain.agent.service.run.entity.RunState;
import com.dasi.ppt.agent.domain.agent.service.tool.Tool.ToolRequest;
import com.dasi.ppt.agent.domain.agent.service.tool.Tool.ToolResponse;
import com.dasi.ppt.agent.domain.agent.service.tool.enumeration.ToolError;
import com.dasi.ppt.agent.domain.agent.service.tool.enumeration.ToolStatus;
import com.dasi.ppt.agent.domain.agent.service.tool.enumeration.ToolType;
import com.dasi.ppt.agent.domain.agent.service.tool.impl.RenderSlide;
import com.dasi.ppt.agent.domain.agent.service.tool.impl.ViewSlide;
import com.dasi.ppt.agent.domain.shared.exception.BusinessException;
import com.dasi.ppt.agent.domain.shared.sse.EventPublisher;
import com.dasi.ppt.agent.domain.shared.sse.SessionChangeArea;
import com.dasi.ppt.agent.domain.shared.sse.SseEvent;
import com.networknt.schema.Error;
import com.networknt.schema.Schema;
import com.networknt.schema.SchemaRegistry;
import com.networknt.schema.SchemaRegistryConfig;
import com.networknt.schema.SpecificationVersion;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.RequiredArgsConstructor;
import org.springframework.ai.chat.messages.AssistantMessage.ToolCall;
import org.springframework.ai.chat.messages.part.MediaPart;
import org.springframework.ai.chat.messages.part.MessagePart;
import org.springframework.ai.chat.messages.part.TextPart;
import org.springframework.ai.content.Media;
import org.springframework.ai.tool.definition.ToolDefinition;
import org.springframework.core.GenericTypeResolver;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;
import org.springframework.util.MimeTypeUtils;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Component
@RequiredArgsConstructor
public class ToolExecutor {

    private static final String TOOL_DEFINITION_PATH_FORMAT = "tools/%s.json";

    private final Map<String, Tool<?>> tools;
    private final Map<ToolType, ToolDefinition> toolDefinitions = new EnumMap<>(ToolType.class);
    private final Map<ToolType, Schema> toolSchemas = new EnumMap<>(ToolType.class);
    private final IAgentRepository agentRepository;
    private final ObjectMapper objectMapper;
    private final EventPublisher eventPublisher;

    @Getter
    @Builder
    @AllArgsConstructor
    @NoArgsConstructor
    public static class ToolContext {
        private ToolCall toolCall;
        private String projectId;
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

    // 静态代码块，将所有预先制定好的 tool schema 一次性加载为内存对象来处理
    {
        SchemaRegistryConfig config = SchemaRegistryConfig.builder().errorMessageKeyword("errorMessage").build();
        SchemaRegistry schemaRegistry = SchemaRegistry.withDefaultDialect(SpecificationVersion.DRAFT_2020_12, builder -> builder.schemaRegistryConfig(config));
        for (ToolType toolType : ToolType.values()) {
            ClassPathResource toolResource = new ClassPathResource(TOOL_DEFINITION_PATH_FORMAT.formatted(toolType.getValue()));
            try (InputStream input = toolResource.getInputStream()) {
                JsonNode document = JsonMapper.shared().readTree(input);
                JsonNode inputSchema = document.required("inputSchema");
                ToolDefinition toolDefinition = ToolDefinition.builder()
                        .name(document.required("name").asString())
                        .description(document.required("description").asString())
                        .inputSchema(inputSchema.toString())
                        .build();
                toolDefinitions.put(toolType, toolDefinition);
                toolSchemas.put(toolType, schemaRegistry.getSchema(inputSchema));
            } catch (IOException ex) {
                throw new UncheckedIOException(ex);
            }
        }
    }

    // 拿到所需工具的 Definitions 直接传递给 Agent
    public List<ToolDefinition> getToolDefinitions(Set<ToolType> toolTypes) {
        return toolDefinitions.entrySet()
                .stream()
                .filter(entry -> toolTypes.contains(entry.getKey()))
                .map(Map.Entry::getValue)
                .toList();
    }

    // 根据所需工具拿到 Schema 进行校验
    public Schema getToolSchema(ToolType toolType) {
        return toolSchemas.get(toolType);
    }

    public ToolResult execute(ToolContext toolContext) {
        // 1. 调用 ID 必须非空且在当前 Run 内唯一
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
        Long callRevision = agentRepository.appendToolMessage(runInfo, toolCallId, MessageType.TOOL_CALL, callJson);
        SseEvent.SessionChanged startEvent = SseEvent.SessionChanged.builder()
                .revision(callRevision.toString())
                .areas(List.of(SessionChangeArea.RUN, SessionChangeArea.HISTORY, SessionChangeArea.CONTEXT))
                .build();
        eventPublisher.publish(runInfo.getSessionId(), startEvent);

        // 3.1 工具存在且可用
        ToolResponse toolResponse = null;
        ToolType toolType = null;
        try {
            toolType = ToolType.fromValue(toolCall.name());
        } catch (BusinessException ex) {
            toolResponse = ToolResponse.builder()
                    .toolStatus(ToolStatus.FAILED)
                    .toolError(ToolError.TOOL_CALL_INVALID)
                    .reason("未找到名为 " + toolCall.name() + " 的工具。")
                    .correction("请核对工具名的拼写和大小写，使用本轮工具列表中的完整名称。")
                    .build();
        }
        if (toolResponse == null && !toolContext.getVisibleTools().contains(toolType)) {
            toolResponse = ToolResponse.builder()
                    .toolStatus(ToolStatus.FAILED)
                    .toolError(ToolError.TOOL_CALL_INVALID)
                    .reason("本轮未开放工具 " + toolCall.name() + "。")
                    .correction("请改用本轮可用的工具，或根据已有信息继续处理。")
                    .build();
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
            List<Error> errors = toolSchemas.get(toolType).validate(arguments);
            if (!errors.isEmpty()) {
                toolResponse = ToolResponse.builder()
                        .toolStatus(ToolStatus.FAILED)
                        .toolError(ToolError.TOOL_ARGUMENT_INVALID)
                        .reason(errors.get(0).toString())
                        .correction("请按 " + toolCall.name() + " 的参数定义修正校验提示中的问题，重新提交完整参数。")
                        .build();
            }
        }

        // 4. Schema 校验通过后反序列化并执行工具，异常直接向上传递
        if (toolResponse == null) {
            Tool<ToolRequest> tool = (Tool<ToolRequest>) tools.get(toolCall.name());
            Class<?> requestType = GenericTypeResolver.resolveTypeArgument(tool.getClass(), Tool.class);
            ToolRequest toolRequest = (ToolRequest) objectMapper.treeToValue(arguments, requestType);
            toolRequest.setToolContext(toolContext);
            toolResponse = tool.execute(toolRequest);
        }

        // 5. 落库并推送 TOOL_RESULT
        String resultJson = objectMapper.writeValueAsString(toolResponse);
        Long resultRevision = agentRepository.appendToolMessage(runInfo, toolCallId, MessageType.TOOL_RESULT, resultJson);
        SseEvent.SessionChanged finishEvent = SseEvent.SessionChanged.builder()
                .revision(resultRevision.toString())
                .areas(List.of(SessionChangeArea.RUN, SessionChangeArea.HISTORY, SessionChangeArea.CONTEXT))
                .build();
        eventPublisher.publish(runInfo.getSessionId(), finishEvent);

        // 6. 先返回响应文本，再按工具类型附上图片
        List<MessagePart> messageParts = new ArrayList<>();
        messageParts.add(TextPart.of(resultJson));
        byte[] image = null;
        if (toolResponse instanceof ViewSlide.Response viewSlideResponse) {
            image = viewSlideResponse.getImage();
        } else if (toolResponse instanceof RenderSlide.Response renderSlideResponse) {
            image = renderSlideResponse.getScreenshot();
        }
        if (image != null) {
            Media media = Media.builder()
                    .mimeType(MimeTypeUtils.IMAGE_PNG)
                    .data(image)
                    .build();
            messageParts.add(MediaPart.of(media));
        }
        return ToolResult.builder()
                .success(toolResponse.getToolStatus() == ToolStatus.COMPLETED)
                .messages(List.copyOf(messageParts))
                .build();
    }

}
