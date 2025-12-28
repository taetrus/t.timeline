package com.kk.timeline.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "app.openrouter")
public record OpenRouterHeadersProperties(String referer, String title) {
}
