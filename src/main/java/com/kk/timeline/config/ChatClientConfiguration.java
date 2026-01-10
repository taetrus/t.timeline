package com.kk.timeline.config;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.web.client.RestClientCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.util.StringUtils;

/**
 * Configuration for AI chat integration.
 * The ChatModel bean is auto-configured by Spring AI OpenAI starter.
 */
@Configuration
@EnableConfigurationProperties(OpenRouterHeadersProperties.class)
public class ChatClientConfiguration {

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
