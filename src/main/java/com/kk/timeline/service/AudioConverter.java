package com.kk.timeline.service;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Converts audio files to WAV format using ffmpeg.
 * WAV is universally supported by all Whisper API implementations,
 * unlike WebM/Opus which fails on stricter OpenAI-compatible endpoints.
 */
@Component
@Slf4j
public class AudioConverter {

    /**
     * Convert audio bytes to 16kHz mono 16-bit PCM WAV using ffmpeg.
     * This is Whisper's native format and is universally supported.
     *
     * @param inputBytes     raw audio bytes (WebM/Opus, MP3, etc.)
     * @param inputExtension file extension hint (e.g., "webm")
     * @return WAV bytes, or original bytes if conversion fails or input is already WAV
     */
    public byte[] convertToWav(byte[] inputBytes, String inputExtension) {
        if ("wav".equalsIgnoreCase(inputExtension)) {
            log.debug("Input is already WAV, skipping conversion");
            return inputBytes;
        }

        Path inputFile = null;
        Path outputFile = null;

        try {
            inputFile = Files.createTempFile("speech-input-", "." + inputExtension);
            outputFile = Files.createTempFile("speech-output-", ".wav");

            Files.write(inputFile, inputBytes);

            // Convert to 16kHz mono 16-bit PCM WAV (optimal for Whisper)
            ProcessBuilder pb = new ProcessBuilder(
                    "ffmpeg", "-y",
                    "-i", inputFile.toString(),
                    "-ar", "16000",
                    "-ac", "1",
                    "-sample_fmt", "s16",
                    outputFile.toString()
            );
            pb.redirectErrorStream(true);

            Process process = pb.start();
            String processOutput = new String(process.getInputStream().readAllBytes());
            int exitCode = process.waitFor();

            if (exitCode != 0) {
                log.warn("ffmpeg conversion failed (exit {}): {}", exitCode, processOutput);
                return inputBytes;
            }

            byte[] wavBytes = Files.readAllBytes(outputFile);
            log.info("Converted {} ({} bytes) to WAV ({} bytes)",
                    inputExtension, inputBytes.length, wavBytes.length);
            return wavBytes;

        } catch (IOException | InterruptedException e) {
            if (e instanceof InterruptedException) {
                Thread.currentThread().interrupt();
            }
            log.warn("Audio conversion failed, using original format: {}", e.getMessage());
            return inputBytes;
        } finally {
            deleteSilently(inputFile);
            deleteSilently(outputFile);
        }
    }

    /**
     * Check if ffmpeg is available on the system.
     */
    public boolean isFfmpegAvailable() {
        try {
            Process p = new ProcessBuilder("ffmpeg", "-version")
                    .redirectErrorStream(true).start();
            p.getInputStream().readAllBytes();
            return p.waitFor() == 0;
        } catch (Exception e) {
            return false;
        }
    }

    private void deleteSilently(Path path) {
        if (path != null) {
            try {
                Files.deleteIfExists(path);
            } catch (IOException ignored) {
            }
        }
    }
}
