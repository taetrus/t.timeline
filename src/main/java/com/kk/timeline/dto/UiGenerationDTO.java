package com.kk.timeline.dto;

import java.time.Instant;

public class UiGenerationDTO {

    public record GenerateUiRequest(String prompt) {}

    public record GenerateUiResponse(
        String id,
        String jsx,
        Instant createdAt
    ) {}

    public record UiArtifactResponse(
        String id,
        String prompt,
        String jsx,
        Instant createdAt
    ) {}
}
