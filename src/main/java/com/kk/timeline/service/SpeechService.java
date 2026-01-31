package com.kk.timeline.service;

import com.kk.timeline.config.SpeechProperties;
import com.kk.timeline.dto.SpeechDTO.HealthResponse;
import com.kk.timeline.dto.SpeechDTO.TranscriptionResponse;
import com.kk.timeline.dto.SpeechDTO.WhisperResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.*;
import org.springframework.stereotype.Service;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;

@Service
@RequiredArgsConstructor
@Slf4j
public class SpeechService {

    private final SpeechProperties speechProperties;
    private final RestTemplate restTemplate = new RestTemplate();

    /**
     * Transcribe audio file using Whisper API.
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
            String url = speechProperties.whisperUrl() + "/v1/audio/transcriptions";
            log.debug("Calling Whisper API at: {}", url);

            // Prepare multipart request
            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.MULTIPART_FORM_DATA);

            MultiValueMap<String, Object> body = new LinkedMultiValueMap<>();

            // Add audio file
            ByteArrayResource fileResource = new ByteArrayResource(audioFile.getBytes()) {
                @Override
                public String getFilename() {
                    String originalFilename = audioFile.getOriginalFilename();
                    return originalFilename != null ? originalFilename : "audio.webm";
                }
            };
            body.add("file", fileResource);

            // Add model
            body.add("model", speechProperties.model());

            // Add language if specified
            if (language != null && !language.isBlank()) {
                body.add("language", language);
            }

            HttpEntity<MultiValueMap<String, Object>> requestEntity = new HttpEntity<>(body, headers);

            log.info("Sending transcription request to Whisper API (model: {}, language: {})",
                    speechProperties.model(), language);

            ResponseEntity<WhisperResponse> response = restTemplate.exchange(
                    url,
                    HttpMethod.POST,
                    requestEntity,
                    WhisperResponse.class
            );

            if (response.getStatusCode().is2xxSuccessful() && response.getBody() != null) {
                String text = response.getBody().text();
                log.info("Transcription successful: {} characters", text != null ? text.length() : 0);
                return TranscriptionResponse.success(text);
            } else {
                log.warn("Whisper API returned unexpected status: {}", response.getStatusCode());
                return TranscriptionResponse.error("Unexpected response from Whisper API");
            }

        } catch (IOException e) {
            log.error("Failed to read audio file", e);
            return TranscriptionResponse.error("Failed to read audio file: " + e.getMessage());
        } catch (RestClientException e) {
            log.error("Failed to call Whisper API", e);
            return TranscriptionResponse.error("Failed to connect to Whisper service: " + e.getMessage());
        }
    }

    /**
     * Check if Whisper service is available.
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

            ResponseEntity<String> response = restTemplate.getForEntity(healthUrl, String.class);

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
