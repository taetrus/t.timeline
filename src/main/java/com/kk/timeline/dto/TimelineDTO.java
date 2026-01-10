package com.kk.timeline.dto;

import java.time.Instant;
import java.util.List;

public class TimelineDTO {

    public record EMResponse(
        Long id,
        String name,
        List<SMResponse> sms
    ) {}

    public record SMResponse(
        Long id,
        Long emId,
        String name,
        Instant startTime,
        Instant endTime,
        List<CMResponse> cms
    ) {}

    public record CMResponse(
        Long id,
        Long smId,
        String name,
        Instant startTime,
        Instant endTime
    ) {}

    public record CreateEMRequest(String name) {}

    public record CreateSMRequest(
        Long emId,
        String name,
        Instant startTime,
        Instant endTime
    ) {}

    public record CreateCMRequest(
        Long smId,
        String name,
        Instant startTime,
        Instant endTime
    ) {}

    public record ChatRequest(String message, String sessionId) {}

    public record ChatResponse(String response, String sessionId, TimelineConfigDTO config) {
        // Constructor without config for backwards compatibility
        public ChatResponse(String response, String sessionId) {
            this(response, sessionId, null);
        }
    }

    public record ChatWithConfigRequest(String message) {}

    public record ChatWithConfigResponse(
        String response,
        com.kk.timeline.dto.TimelineConfigDTO config
    ) {}
}
