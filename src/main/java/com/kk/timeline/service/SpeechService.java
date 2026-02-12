package com.kk.timeline.service;

import com.kk.timeline.config.SpeechProperties;
import com.kk.timeline.dto.SpeechDTO.HealthResponse;
import com.kk.timeline.dto.SpeechDTO.TranscriptionResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.audio.transcription.AudioTranscriptionPrompt;
import org.springframework.ai.audio.transcription.AudioTranscriptionResponse;
import org.springframework.ai.openai.OpenAiAudioTranscriptionModel;
import org.springframework.ai.openai.OpenAiAudioTranscriptionOptions;
import org.springframework.ai.openai.api.OpenAiAudioApi;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.multipart.MultipartFile;

import jakarta.annotation.PostConstruct;
import java.io.IOException;

/**
 * Service for speech-to-text transcription using Spring AI's OpenAiAudioTranscriptionModel.
 *
 * This service connects to a local Whisper server (OpenAI-compatible API) for transcription,
 * independent of the chat model which uses OpenRouter.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class SpeechService {

    private final OpenAiAudioTranscriptionModel transcriptionModel;
    private final SpeechProperties speechProperties;
    private final RestTemplate restTemplate;
    private final AudioConverter audioConverter;

    @PostConstruct
    void logConversionCapability() {
        if (speechProperties.convertToWav()) {
            if (audioConverter.isFfmpegAvailable()) {
                log.info("Audio conversion enabled: ffmpeg is available, WebM/Opus will be converted to WAV");
            } else {
                log.warn("Audio conversion enabled but ffmpeg is NOT installed. "
                        + "WebM/Opus audio may fail with strict Whisper APIs. "
                        + "Install ffmpeg or set app.speech.convert-to-wav=false");
            }
        } else {
            log.info("Audio conversion disabled (app.speech.convert-to-wav=false)");
        }
    }

    /**
     * Transcribe audio file using Spring AI's OpenAiAudioTranscriptionModel.
     *
     * @param audioFile The audio file to transcribe (WebM/Opus format)
     * @param language  Optional language hint (e.g., "en", "tr")
     * @return Transcription response with text or error
     */
    public TranscriptionResponse transcribe(MultipartFile audioFile, String language) {
        if (!speechProperties.enabled()) {
            return TranscriptionResponse.error("Speech-to-text is disabled");
        }

        try {
            log.info("Transcribing audio using Spring AI (model: {}, language: {})",
                    speechProperties.model(), language);

            // Convert MultipartFile to Spring Resource
            Resource audioResource = createAudioResource(audioFile);

            // Build transcription options with optional language
            OpenAiAudioTranscriptionOptions.Builder optionsBuilder = OpenAiAudioTranscriptionOptions.builder()
                    .model(speechProperties.model())
                    .responseFormat(OpenAiAudioApi.TranscriptResponseFormat.JSON)
                    .temperature(0.0f);

            if (language != null && !language.isBlank()) {
                optionsBuilder.language(language);
            }

            // Create prompt with audio and options
            AudioTranscriptionPrompt prompt = new AudioTranscriptionPrompt(
                    audioResource,
                    optionsBuilder.build()
            );

            // Call Spring AI transcription model
            AudioTranscriptionResponse response = transcriptionModel.call(prompt);

            String text = response.getResult().getOutput();
            log.info("Transcription successful: {} characters", text != null ? text.length() : 0);

            return TranscriptionResponse.success(text);

        } catch (IOException e) {
            log.error("Failed to read audio file", e);
            return TranscriptionResponse.error("Failed to read audio file: " + e.getMessage());
        } catch (Exception e) {
            log.error("Failed to transcribe audio", e);
            return TranscriptionResponse.error("Failed to transcribe audio: " + e.getMessage());
        }
    }

    /**
     * Convert MultipartFile to a Spring Resource, optionally converting to WAV for compatibility.
     * WAV is universally supported by all Whisper API implementations, unlike WebM/Opus
     * which fails on stricter OpenAI-compatible endpoints (e.g., whisper-large-v3).
     */
    private Resource createAudioResource(MultipartFile audioFile) throws IOException {
        String originalFilename = audioFile.getOriginalFilename();
        if (originalFilename == null || originalFilename.isBlank()) {
            originalFilename = "audio.webm";
        }

        String extension = originalFilename.contains(".")
                ? originalFilename.substring(originalFilename.lastIndexOf('.') + 1)
                : "webm";

        byte[] audioBytes = audioFile.getBytes();
        String outputFilename = originalFilename;

        if (speechProperties.convertToWav() && !"wav".equalsIgnoreCase(extension)) {
            log.info("Converting {} audio to WAV for Whisper compatibility", extension);
            byte[] converted = audioConverter.convertToWav(audioBytes, extension);
            if (converted != audioBytes) {
                // Conversion succeeded — use WAV bytes and filename
                audioBytes = converted;
                outputFilename = "audio.wav";
            }
            // If conversion failed, audioConverter returned the original bytes;
            // keep original filename so the API gets the correct format hint
        }

        final byte[] finalBytes = audioBytes;
        final String finalFilename = outputFilename;

        return new ByteArrayResource(finalBytes) {
            @Override
            public String getFilename() {
                return finalFilename;
            }
        };
    }

    /**
     * Check if Whisper service is available.
     *
     * Note: Spring AI has no health check API equivalent, so we use RestTemplate directly.
     *
     * @return Health response indicating availability
     */
    public HealthResponse checkHealth() {
        if (!speechProperties.enabled()) {
            return HealthResponse.unavailable("Speech-to-text is disabled in configuration");
        }

        try {
            // Try to reach the Whisper server health endpoint
            // faster-whisper-server uses /health, standard OpenAI uses /v1/models
            String healthUrl = speechProperties.whisperUrl() + "/health";
            log.debug("Checking Whisper health at: {}", healthUrl);

            var response = restTemplate.getForEntity(healthUrl, String.class);

            if (response.getStatusCode().is2xxSuccessful()) {
                log.info("Whisper service is available");
                return HealthResponse.ok();
            } else {
                log.warn("Whisper service returned status: {}", response.getStatusCode());
                return HealthResponse.unavailable("Whisper service returned status: " + response.getStatusCode());
            }

        } catch (RestClientException e) {
            log.warn("Cannot reach Whisper service: {}", e.getMessage());
            return HealthResponse.unavailable("Cannot connect to Whisper service at " + speechProperties.whisperUrl());
        }
    }
}
