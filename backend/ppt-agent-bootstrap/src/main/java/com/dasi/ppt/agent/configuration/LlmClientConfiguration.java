package com.dasi.ppt.agent.configuration;

import com.dasi.ppt.agent.domain.shared.service.ThreadService;
import lombok.RequiredArgsConstructor;
import okhttp3.Interceptor;
import okhttp3.OkHttpClient;
import okhttp3.Response;
import org.springframework.ai.anthropic.AnthropicChatModel;
import org.springframework.ai.openai.responses.OpenAiResponsesChatModel;
import org.springframework.beans.factory.config.ConfigurableBeanFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Scope;

import java.io.IOException;
import java.time.Duration;
import java.util.concurrent.CancellationException;
import java.util.concurrent.Future;

@Configuration(proxyBeanMethods = false)
public class LlmClientConfiguration {

    private final RunCancellationInterceptor runCancellationInterceptor;

    public LlmClientConfiguration(ThreadService threadService) {
        this.runCancellationInterceptor = new RunCancellationInterceptor(threadService);
    }

    @Bean
    OkHttpClient jevHttpClient() {
        return new OkHttpClient.Builder()
                .addInterceptor(runCancellationInterceptor)
                .connectTimeout(Duration.ofSeconds(10))
                .callTimeout(Duration.ofSeconds(20))
                .readTimeout(Duration.ZERO)
                .writeTimeout(Duration.ZERO)
                .followRedirects(false)
                .retryOnConnectionFailure(false)
                .build();
    }

    @Bean
    @Scope(ConfigurableBeanFactory.SCOPE_PROTOTYPE)
    OpenAiResponsesChatModel.Builder responsesModelBuilder() {
        return OpenAiResponsesChatModel.builder()
                .httpClientBuilderCustomizer(builder -> builder.interceptor(runCancellationInterceptor));
    }

    @Bean
    @Scope(ConfigurableBeanFactory.SCOPE_PROTOTYPE)
    AnthropicChatModel.Builder anthropicModelBuilder() {
        return AnthropicChatModel.builder()
                .httpClientBuilderCustomizer(builder -> builder.interceptor(runCancellationInterceptor));
    }

    @RequiredArgsConstructor
    private static final class RunCancellationInterceptor implements Interceptor {

        private final ThreadService threadService;

        @Override
        public Response intercept(Chain chain) throws IOException {
            Future<?> task = threadService.current();
            if (task == null) {
                return chain.proceed(chain.request());
            }

            threadService.registerCancellation(chain.call()::cancel);
            try {
                if (task.isCancelled()) {
                    throw new CancellationException();
                }
                return chain.proceed(chain.request());
            } catch (IOException ex) {
                if (task.isCancelled()) {
                    throw new CancellationException();
                }
                throw ex;
            } finally {
                threadService.removeCancellation(task);
            }
        }
    }
}
