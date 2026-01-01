package com.kk.timeline.dto;

/**
 * Result of AI-generated timeline UI code.
 */
public record UIGenerationResult(
    String jsx,
    String css,
    String description
) {
    public static UIGenerationResult error(String message) {
        return new UIGenerationResult(null, null, "Error: " + message);
    }
}
