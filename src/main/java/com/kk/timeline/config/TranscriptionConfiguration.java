package com.kk.timeline.config;

import org.springframework.context.annotation.Configuration;

/**
 * Configuration for Spring AI audio transcription.
 *
 * The OpenAiAudioTranscriptionModel bean is now auto-configured by Spring AI
 * using properties from application.yml and the active profile (openrouter/lmstudio).
 *
 * Previously, this class manually created OpenAiAudioApi with a hardcoded local
 * Whisper URL and dummy API key. This was removed so that audio transcription
 * inherits the same base-url, api-key, and RestClient customizers (including
 * OpenRouter headers) as the chat model.
 *
 * Audio-specific options (model, response-format, temperature) are configured in:
 *   spring.ai.openai.audio.transcription.options.*
 */
@Configuration
public class TranscriptionConfiguration {
    // Auto-configuration handles OpenAiAudioTranscriptionModel creation.
    // RestTemplate for health checks is defined in RestClientConfig.
}
