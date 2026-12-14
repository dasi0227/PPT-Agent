package com.dasi.ppt.agent.domain.agent.service.action;

import com.dasi.ppt.agent.domain.agent.service.action.ActionExecutor.ActionContext;
import com.dasi.ppt.agent.domain.shared.gateway.ILlmGateway;
import com.dasi.ppt.agent.domain.shared.enumeration.ErrorCode;
import com.dasi.ppt.agent.domain.shared.exception.BusinessException;
import com.networknt.schema.Error;
import com.networknt.schema.Schema;
import com.networknt.schema.SchemaRegistry;
import com.networknt.schema.SchemaRegistryConfig;
import com.networknt.schema.SpecificationVersion;
import lombok.RequiredArgsConstructor;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.tool.definition.ToolDefinition;
import org.springframework.stereotype.Component;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;
import java.util.regex.Pattern;

import static com.dasi.ppt.agent.domain.shared.exception.BusinessException.failed;
import static com.dasi.ppt.agent.domain.shared.exception.BusinessException.invalid;

@Component
@RequiredArgsConstructor
public class ActionModel {

    private static final int MAX_CORRECTIONS = 1;
    private static final Pattern LINE_BREAK = Pattern.compile("\\R");

    private final ILlmGateway llmGateway;
    private final ObjectMapper objectMapper;
    private final SchemaRegistry schemaRegistry = SchemaRegistry.withDefaultDialect(SpecificationVersion.DRAFT_2020_12,
            builder -> builder.schemaRegistryConfig(SchemaRegistryConfig.builder().errorMessageKeyword("errorMessage").build()));
    private final Map<String, Schema> schemas = new ConcurrentHashMap<>();

    public <T> T call(ActionContext context, List<Message> messages, List<ToolDefinition> toolDefinitions,
                      Function<JsonNode, T> parseResult) {
        // 1. 直接使用本次 Prompt 提供的唯一输出工具，按同一份定义校验参数
        ToolDefinition tool = toolDefinitions.get(0);
        Schema schema = schemas.computeIfAbsent(tool.name(), name -> schemaRegistry.getSchema(tool.inputSchema()));
        List<Message> conversation = new ArrayList<>(messages);

        for (int attempt = 0; ; attempt++) {
            // 2. 调用失败和取消由上层处理，只有已返回的产物可以纠错
            context.checkCancelled();
            ILlmGateway.LlmRequest llmRequest = ILlmGateway.LlmRequest.builder()
                    .messages(List.copyOf(conversation))
                    .toolDefinitions(toolDefinitions)
                    .modelConfigs(context.getModelConfigs())
                    .build();
            AssistantMessage assistant = llmGateway.call(llmRequest).getAssistantMessage();
            context.checkCancelled();

            // 3. 校验输出形式、参数格式与当前操作的业务约束
            List<AssistantMessage.ToolCall> calls = assistant.getToolCalls();
            String parameters = calls.size() == 1 ? calls.get(0).arguments() : null;
            String text = assistant.getText();
            try {
                if (calls.size() != 1 || !tool.name().equals(calls.get(0).name())
                        || (text != null && !text.isBlank()) || !assistant.getMedia().isEmpty()) {
                    throw invalid("只能调用一次 " + tool.name() + "，不得附加普通正文、媒体或其他调用。");
                }
                if (parameters == null || parameters.isBlank()) {
                    throw invalid("工具参数不能为空。");
                }
                JsonNode arguments;
                try {
                    arguments = objectMapper.reader()
                            .with(DeserializationFeature.FAIL_ON_TRAILING_TOKENS)
                            .with(DeserializationFeature.FAIL_ON_READING_DUP_TREE_KEY)
                            .readTree(parameters);
                } catch (JacksonException ex) {
                    throw invalid("工具参数必须是单个完整的 JSON 对象，不能包含重复字段或额外文本。");
                }
                List<Error> errors = schema.validate(arguments);
                if (!errors.isEmpty()) {
                    throw invalid(errors.get(0).toString());
                }
                return parseResult.apply(arguments);
            } catch (BusinessException ex) {
                if (ex.getErrorCode() != ErrorCode.INVALID_ARGUMENT) {
                    throw ex;
                }
                if (attempt == MAX_CORRECTIONS) {
                    throw failed(ErrorCode.LLM_CALL_FAILED, tool.name() + " 返回的产物无效：" + ex.getMessage());
                }

                // 4. 只在本操作内将上次参数作为草稿反馈，不回放无效的工具调用
                if (parameters != null && !parameters.isBlank()) {
                    conversation.add(AssistantMessage.builder().content(parameters).build());
                }
                conversation.add(UserMessage.builder()
                        .text("上一次输出未通过校验：" + ex.getMessage() + " 请修正后重新调用 " + tool.name() + "，提交完整结果。")
                        .build());
            }
        }
    }

    public static String title(JsonNode arguments) {
        String title = arguments.get("title").asString();
        if (title.isBlank() || LINE_BREAK.matcher(title).find()) {
            throw invalid("title 必须是非空的单行标题。");
        }
        return title.strip();
    }

    public static String content(JsonNode arguments) {
        String content = arguments.get("content").asString();
        if (content.isBlank()) {
            throw invalid("content 必须包含完整正文。");
        }
        return content;
    }

    public static List<String> lines(JsonNode arguments, String field) {
        LinkedHashSet<String> lines = new LinkedHashSet<>();
        for (JsonNode item : arguments.get(field)) {
            String line = item.asString();
            if (line.isBlank() || LINE_BREAK.matcher(line).find() || !lines.add(line.strip())) {
                throw invalid(field + " 中的每一项都必须是非空且互不重复的单行文本。");
            }
        }
        return List.copyOf(lines);
    }
}
