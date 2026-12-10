package com.dasi.ppt.agent.configuration;

import okhttp3.OkHttpClient;
import org.springframework.ai.anthropic.AnthropicChatModel;
import org.springframework.ai.openai.responses.OpenAiResponsesChatModel;
import org.springframework.beans.factory.config.ConfigurableBeanFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Scope;

import java.time.Duration;

@Configuration(proxyBeanMethods = false)
public class LlmClientConfiguration {

    @Bean
    OkHttpClient jevHttpClient() {
        return new OkHttpClient.Builder()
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
        return OpenAiResponsesChatModel.builder();
    }

    @Bean
    @Scope(ConfigurableBeanFactory.SCOPE_PROTOTYPE)
    AnthropicChatModel.Builder anthropicModelBuilder() {
        return AnthropicChatModel.builder();
    }
}
