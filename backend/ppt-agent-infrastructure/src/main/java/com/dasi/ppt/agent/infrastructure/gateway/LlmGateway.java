package com.dasi.ppt.agent.infrastructure.gateway;

import com.dasi.ppt.agent.domain.setting.model.entity.ModelConfigSettings;
import com.dasi.ppt.agent.domain.shared.enumeration.ErrorCode;
import com.dasi.ppt.agent.domain.shared.exception.GatewayException;
import com.dasi.ppt.agent.domain.shared.gateway.ILlmGateway;
import com.dasi.ppt.agent.domain.shared.service.ThreadService;
import lombok.RequiredArgsConstructor;
import okhttp3.Interceptor;
import org.springframework.ai.anthropic.AnthropicChatModel;
import org.springframework.ai.anthropic.AnthropicChatOptions;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.metadata.FinishReasonCategory;
import org.springframework.ai.chat.metadata.Usage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.openai.responses.OpenAiResponsesChatModel;
import org.springframework.ai.openai.responses.OpenAiResponsesChatOptions;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.ai.tool.definition.ToolDefinition;
import org.springframework.beans.factory.ObjectFactory;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CancellationException;

@Component
@RequiredArgsConstructor
public class LlmGateway implements ILlmGateway {

    private static final Duration REQUEST_TIMEOUT = Duration.ofSeconds(80);

    private final ObjectFactory<OpenAiResponsesChatModel.Builder> openaiBuilder;
    private final ObjectFactory<AnthropicChatModel.Builder> anthropicBuilder;
    private final ThreadService threadService;

    @Override
    public LlmResponse call(LlmRequest llmRequest) {
        RuntimeException lastFailure = null;

        // 1.1 准备提示词、用量列表和工具定义
        Prompt prompt = new Prompt(llmRequest.getMessages());
        List<Usage> usages = new ArrayList<>();
        List<ToolCallback> toolCallbacks = llmRequest.getToolDefinitions().stream().map(this::toolDefinition).toList();

        // 1.2 同模型重试发生在 SDK 内部，每次实际发送前同步检查任务
        Interceptor beforeRequest = chain -> {
            threadService.checkCancelled();
            return chain.proceed(chain.request());
        };

        // 2. 按请求中的顺序尝试模型
        for (ModelConfigSettings modelConfig : llmRequest.getModelConfigs()) {
            // 2.1 每次尝试模型前检查取消
            threadService.checkCancelled();
            ChatModel chatModel = switch (modelConfig.getProtocol()) {
                case RESPONSES -> openaiBuilder.getObject()
                        .httpClientBuilderCustomizer(builder -> builder.interceptor(beforeRequest))
                        .options(OpenAiResponsesChatOptions.builder()
                                .baseUrl(modelConfig.getBaseUrl())
                                .apiKey(modelConfig.getKey())
                                .model(modelConfig.getModel())
                                .maxTokens(4096)
                                .timeout(REQUEST_TIMEOUT)
                                .maxRetries(1)
                                .toolCallbacks(toolCallbacks)
                                .build())
                        .build();
                case ANTHROPIC -> anthropicBuilder.getObject()
                        .httpClientBuilderCustomizer(builder -> builder.interceptor(beforeRequest))
                        .options(AnthropicChatOptions.builder()
                                .baseUrl(modelConfig.getBaseUrl())
                                .apiKey(modelConfig.getKey())
                                .model(modelConfig.getModel())
                                .maxTokens(4096)
                                .timeout(REQUEST_TIMEOUT)
                                .maxRetries(1)
                                .toolCallbacks(toolCallbacks)
                                .build())
                        .build();
            };

            // 2.2 请求失败时先排除取消，再决定是否切换模型
            ChatResponse chatResponse;
            try {
                chatResponse = chatModel.call(prompt);
            } catch (RuntimeException ex) {
                for (Throwable cause = ex; cause != null; cause = cause.getCause()) {
                    if (cause instanceof CancellationException cancellation) {
                        throw cancellation;
                    }
                }
                threadService.checkCancelled();
                lastFailure = ex;
                continue;
            }

            // 2.3 仅在任务仍有效时采纳响应及用量
            threadService.checkCancelled();
            usages.add(chatResponse.getMetadata().getUsage());

            // 2.4 校验响应，失败时保留原因并尝试下一个模型
            Generation generation = chatResponse.getResult();
            if (generation == null) {
                lastFailure = new IllegalStateException("模型返回空响应");
                continue;
            }
            FinishReasonCategory category = generation.getMetadata().getFinishReasonCategory();
            if (category != FinishReasonCategory.COMPLETED && category != FinishReasonCategory.TOOL_CALL) {
                lastFailure = new IllegalStateException("模型响应未成功结束：" + category + "（" + generation.getMetadata().getFinishReason() + "）");
                continue;
            }
            AssistantMessage assistantMessage = generation.getOutput();
            if (assistantMessage.getParts().isEmpty()) {
                lastFailure = new IllegalStateException("模型返回空响应");
                continue;
            }

            // 2.5 返回成功响应和累计用量
            return LlmResponse.builder()
                    .assistantMessage(assistantMessage)
                    .usages(usages)
                    .build();
        }

        // 3. 所有模型均失败，保留最后一次失败原因
        throw new GatewayException(ErrorCode.LLM_CALL_FAILED, ErrorCode.LLM_CALL_FAILED.getDefaultMessage(), lastFailure);
    }

    private ToolCallback toolDefinition(ToolDefinition toolDefinition) {
        return new ToolCallback() {
            @Override
            public ToolDefinition getToolDefinition() {
                return toolDefinition;
            }

            @Override
            public String call(String input) {
                throw new IllegalStateException("工具由 ToolExecutor 执行");
            }
        };
    }
}
