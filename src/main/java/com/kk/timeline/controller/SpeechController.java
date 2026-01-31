package com.kk.timeline.controller;

import com.kk.timeline.dto.SpeechDTO.HealthResponse;
import com.kk.timeline.dto.SpeechDTO.TranscriptionResponse;
import com.kk.timeline.service.SpeechService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/speech")
@RequiredArgsConstructor
@Slf4j
public class SpeechController {

    private final SpeechService speechService;

    /**
     * Transcribe audio file to text.
     *
     * @param file     Audio file (WebM/Opus, MP3, WAV, etc.)
     * @param language Optional language hint (ISO 639-1, e.g., "en", "tr")
     * @return Transcription result with text or error
     */
    @PostMapping(value = "/transcribe", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<TranscriptionResponse> transcribe(
            @RequestParam("file") MultipartFile file,
            @RequestParam(value = "language", required = false) String language
    ) {
        log.info("Received transcription request: {} bytes, type: {}, language: {}",
                file.getSize(), file.getContentType(), language);

        if (file.isEmpty()) {
            return ResponseEntity.badRequest()
                    .body(TranscriptionResponse.error("No audio file provided"));
        }

        TranscriptionResponse response = speechService.transcribe(file, language);

        if (response.success()) {
            return ResponseEntity.ok(response);
        } else {
            // Return 200 with error in body for easier frontend handling
            return ResponseEntity.ok(response);
        }
    }

    /**
     * Check if speech-to-text service is available.
     *
     * @return Health status of Whisper service
     */
    @GetMapping("/health")
    public ResponseEntity<HealthResponse> health() {
        HealthResponse response = speechService.checkHealth();
        return ResponseEntity.ok(response);
    }
}
