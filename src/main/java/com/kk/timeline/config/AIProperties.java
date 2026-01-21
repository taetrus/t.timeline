package com.kk.timeline.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

@ConfigurationProperties(prefix = "app.ai")
public record AIProperties(
    String systemPromptPath,
    Duration requestTimeout
) {
    public AIProperties {
        // Default timeout of 30 seconds if not specified
        if (requestTimeout == null) {
            requestTimeout = Duration.ofSeconds(30);
        }
    }
}
