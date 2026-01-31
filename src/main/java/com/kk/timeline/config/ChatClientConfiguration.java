package com.kk.timeline.config;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.web.client.RestClientCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.util.StringUtils;

/**
 * Configuration for AI chat integration.
 * The ChatModel bean is auto-configured by Spring AI OpenAI starter.
 */
@Configuration
@EnableConfigurationProperties({OpenRouterHeadersProperties.class, AIProperties.class, SpeechProperties.class})
public class ChatClientConfiguration {

    /**
     * Configure request timeout for AI requests.
     * This applies to all RestClient instances including Spring AI's internal client.
     */
    @Bean
    public RestClientCustomizer aiRequestTimeoutCustomizer(AIProperties aiProperties) {
        return restClientBuilder -> {
            SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
            int timeoutMs = (int) aiProperties.requestTimeout().toMillis();
            requestFactory.setConnectTimeout(timeoutMs);
            requestFactory.setReadTimeout(timeoutMs);
            restClientBuilder.requestFactory(requestFactory);
        };
    }

    /**
     * OpenRouter requires HTTP-Referer and X-Title headers for usage visibility.
     * These headers are added when non-empty values are provided.
     * This customizer is automatically applied to all RestClient instances,
     * including those used internally by Spring AI.
     *
     * Only active when app.openrouter.enabled=true (OpenRouter profile).
     * Disabled for local LLM servers like LMStudio that don't need these headers.
     */
    @Bean
    @ConditionalOnProperty(name = "app.openrouter.enabled", havingValue = "true")
    public RestClientCustomizer openRouterHeaders(OpenRouterHeadersProperties properties) {
        return restClientBuilder -> {
            if (StringUtils.hasText(properties.referer())) {
                restClientBuilder.defaultHeader("HTTP-Referer", properties.referer());
            }
            if (StringUtils.hasText(properties.title())) {
                restClientBuilder.defaultHeader("X-Title", properties.title());
            }
        };
    }
}
