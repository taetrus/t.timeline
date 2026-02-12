package com.kk.timeline.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "app.speech")
public record SpeechProperties(
    boolean enabled,
    String whisperUrl,
    String model,
    boolean convertToWav
) {
    public SpeechProperties {
        // Defaults if not specified
        if (whisperUrl == null || whisperUrl.isBlank()) {
            whisperUrl = "http://localhost:8000";
        }
        if (model == null || model.isBlank()) {
            model = "base";
        }
    }
}
