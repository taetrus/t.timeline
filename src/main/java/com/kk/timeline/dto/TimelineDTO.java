package com.kk.timeline.dto;

import java.time.Instant;
import java.util.List;

public class TimelineDTO {

    public record EntityResponse(
        Long id,
        String name,
        List<StateMachineResponse> stateMachines
    ) {}

    public record StateMachineResponse(
        Long id,
        Long entityId,
        String name,
        Instant startTime,
        Instant endTime,
        List<ConcurrentModeResponse> concurrentModes
    ) {}

    public record ConcurrentModeResponse(
        Long id,
        Long stateMachineId,
        String name,
        Instant startTime,
        Instant endTime
    ) {}

    public record CreateEntityRequest(String name) {}

    public record CreateStateMachineRequest(
        Long entityId,
        String name,
        Instant startTime,
        Instant endTime
    ) {}

    public record CreateConcurrentModeRequest(
        Long stateMachineId,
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
