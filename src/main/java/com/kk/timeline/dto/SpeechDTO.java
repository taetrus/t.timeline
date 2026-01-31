package com.kk.timeline.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

/**
 * DTOs for speech-to-text API.
 */
public class SpeechDTO {

    /**
     * Response from transcription endpoint.
     */
    public record TranscriptionResponse(
        String text,
        boolean success,
        String error
    ) {
        public static TranscriptionResponse success(String text) {
            return new TranscriptionResponse(text, true, null);
        }

        public static TranscriptionResponse error(String error) {
            return new TranscriptionResponse(null, false, error);
        }
    }

    /**
     * Health check response for Whisper service.
     */
    public record HealthResponse(
        boolean available,
        String message
    ) {
        public static HealthResponse ok() {
            return new HealthResponse(true, "Whisper service is available");
        }

        public static HealthResponse unavailable(String reason) {
            return new HealthResponse(false, reason);
        }
    }

    /**
     * Whisper API transcription response (OpenAI-compatible format).
     */
    @JsonIgnoreProperties(ignoreUnknown = true)
    public record WhisperResponse(
        String text
    ) {}
}
