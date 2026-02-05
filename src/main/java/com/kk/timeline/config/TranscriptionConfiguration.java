package com.kk.timeline.config;

import org.springframework.ai.openai.OpenAiAudioTranscriptionModel;
import org.springframework.ai.openai.OpenAiAudioTranscriptionOptions;
import org.springframework.ai.openai.api.OpenAiAudioApi;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.client.RestTemplate;

/**
 * Configuration for Spring AI audio transcription.
 *
 * This creates a separate OpenAiAudioTranscriptionModel that points to the local
 * Whisper server, independent of the chat model which uses OpenRouter.
 *
 * The local Whisper server (faster-whisper-server) uses an OpenAI-compatible API,
 * so we can use Spring AI's OpenAI audio client directly.
 */
@Configuration
@ConditionalOnProperty(name = "app.speech.enabled", havingValue = "true", matchIfMissing = true)
public class TranscriptionConfiguration {

    /**
     * Creates a transcription model that connects to the local Whisper server.
     *
     * This bean is only created if Spring AI's auto-configuration doesn't provide one,
     * allowing us to use the app.speech.* properties while leveraging Spring AI's
     * audio transcription infrastructure.
     */
    @Bean
    @ConditionalOnMissingBean(OpenAiAudioTranscriptionModel.class)
    public OpenAiAudioTranscriptionModel transcriptionModel(SpeechProperties speechProperties) {
        OpenAiAudioApi audioApi = OpenAiAudioApi.builder()
                .baseUrl(speechProperties.whisperUrl())
                .apiKey("whisper-local")  // Local Whisper ignores API key, but Spring AI requires non-empty
                .build();

        OpenAiAudioTranscriptionOptions options = OpenAiAudioTranscriptionOptions.builder()
                .model(speechProperties.model())
                .responseFormat(OpenAiAudioApi.TranscriptResponseFormat.JSON)
                .temperature(0.0f)
                .build();

        return new OpenAiAudioTranscriptionModel(audioApi, options);
    }

    /**
     * RestTemplate for health check (Spring AI has no health check equivalent).
     */
    @Bean
    @ConditionalOnMissingBean
    public RestTemplate restTemplate() {
        return new RestTemplate();
    }
}
