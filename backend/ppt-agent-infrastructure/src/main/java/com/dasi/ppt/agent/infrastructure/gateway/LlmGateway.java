package com.dasi.ppt.agent.infrastructure.gateway;

import com.dasi.ppt.agent.domain.agent.model.entity.CancellationSignal;
import com.dasi.ppt.agent.domain.setting.model.entity.ModelConfigSettings;
import com.dasi.ppt.agent.domain.shared.exception.ErrorCode;
import com.dasi.ppt.agent.domain.shared.exception.GatewayException;
import com.dasi.ppt.agent.domain.shared.gateway.ILlmGateway;
import lombok.RequiredArgsConstructor;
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
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CancellationException;

@Component
@RequiredArgsConstructor
public class LlmGateway implements ILlmGateway {

    private static final Duration REQUEST_TIMEOUT = Duration.ofSeconds(80);

    private final ObjectProvider<OpenAiResponsesChatModel.Builder> openaiBuilders;
    private final ObjectProvider<AnthropicChatModel.Builder> anthropicBuilders;

    @Override
    public LlmResponse call(LlmRequest llmRequest, CancellationSignal cancellation) {
        RuntimeException lastFailure = null;

        // 1. 准备提示词、用量列表和工具定义
        Prompt prompt = new Prompt(llmRequest.getMessages());
        List<Usage> usages = new ArrayList<>();
        List<ToolCallback> toolCallbacks = llmRequest.getToolDefinitions().stream().map(this::toolDefinition).toList();

        // 2. 按请求中的顺序尝试模型
        for (ModelConfigSettings modelConfig : llmRequest.getModelConfigs()) {
            // 2.1 开始前检查一次
            checkCancel(cancellation);
            // 2.2 构造请求客户端
            ChatModel chatModel = switch (modelConfig.getProtocol()) {
                case RESPONSES -> openaiBuilders.getObject()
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
                case ANTHROPIC -> anthropicBuilders.getObject()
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

            // 2.3 执行模型调用，抛出异常时先检查取消，再尝试下一个模型
            ChatResponse chatResponse;
            try {
                chatResponse = chatModel.call(prompt);
            } catch (CancellationException ex) {
                throw ex;
            } catch (RuntimeException ex) {
                checkCancel(cancellation);
                lastFailure = ex;
                continue;
            }

            // 2.4 先记录已返回的用量，再检查取消
            usages.add(chatResponse.getMetadata().getUsage());
            checkCancel(cancellation);

            // 2.5 校验响应，失败时保留原因并尝试下一个模型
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

            // 2.6 返回成功响应和累计用量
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

    private void checkCancel(CancellationSignal cancellation) {
        if (cancellation.isCancelled() || Thread.currentThread().isInterrupted()) {
            throw new CancellationException("模型调用已取消");
        }
    }
}
