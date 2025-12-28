package com.kk.timeline.config;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.web.client.RestClientCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.util.StringUtils;

@Configuration
@EnableConfigurationProperties(OpenRouterHeadersProperties.class)
public class ChatClientConfiguration {

    @Bean
    public ChatClient chatClient(ChatClient.Builder builder) {
        return builder.build();
    }

    /**
     * OpenRouter requires HTTP-Referer and X-Title headers for usage visibility.
     * These headers are added when non-empty values are provided.
     */
    @Bean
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
