package com.kk.timeline.ai;

import com.fasterxml.jackson.annotation.JsonClassDescription;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.annotation.JsonPropertyDescription;
import com.kk.timeline.domain.CM;
import com.kk.timeline.domain.E;
import com.kk.timeline.domain.SM;
import com.kk.timeline.service.TimelineService;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Description;

import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.function.Function;

/**
 * Spring AI Function Calling definitions for Timeline operations.
 * These functions can be invoked by the LLM to query and manipulate timeline data.
 *
 * Spring AI 1.1.2 auto-discovers @Bean methods that return Function<T, R>.
 * The bean method name becomes the function name exposed to the LLM.
 * These bean names must be registered in OpenAiChatOptions using .toolNames()
 * for the LLM to invoke them during chat interactions.
 *
 * @see TimelineAIService where toolNames are configured
 */
@Configuration
@RequiredArgsConstructor
public class TimelineFunctions {

    public static final Set<String> TOOL_NAMES = Set.of(
        "getAllEntities",
        "getEntityById",
        "getStateMachinesForEntity",
        "getConcurrentModesForStateMachine",
        "createEntity",
        "createStateMachine",
        "createConcurrentMode"
    );

    private final TimelineService timelineService;

    // ==================== Query Functions ====================

    @Bean
    @Description("Get all entities in the timeline system")
    public Function<EmptyRequest, List<E>> getAllEntities() {
        return request -> timelineService.getAllEntities();
    }

    @Bean
    @Description("Get a specific entity by its ID")
    public Function<GetEntityRequest, E> getEntityById() {
        return request -> timelineService.getEntityById(request.id())
            .orElseThrow(() -> new IllegalArgumentException("Entity not found with ID: " + request.id()));
    }

    @Bean
    @Description("Get all SMs for a specific entity")
    public Function<GetSMsRequest, List<SM>> getStateMachinesForEntity() {
        return request -> timelineService.getStateMachinesForEntity(request.entityId());
    }

    @Bean
    @Description("Get all CMs for a specific SM")
    public Function<GetCMsRequest, List<CM>> getConcurrentModesForStateMachine() {
        return request -> timelineService.getConcurrentModesForStateMachine(request.smId());
    }

    // ==================== Create Functions ====================

    @Bean
    @Description("Create a new entity in the timeline system")
    public Function<CreateEntityRequest, E> createEntity() {
        return request -> timelineService.createEntity(request.name());
    }

    @Bean
    @Description("Create a new SM for an entity. SMs must be non-overlapping and contiguous within an entity. Time format: ISO-8601 (e.g., 2024-01-01T10:00:00Z)")
    public Function<CreateSMRequest, SM> createStateMachine() {
        return request -> timelineService.createStateMachine(
            request.entityId(),
            request.name(),
            Instant.parse(request.startTime()),
            Instant.parse(request.endTime())
        );
    }

    @Bean
    @Description("Create a new CM within an SM. CMs must start at or after the SM start time but may extend beyond SM end time. Time format: ISO-8601 (e.g., 2024-01-01T10:00:00Z)")
    public Function<CreateCMRequest, CM> createConcurrentMode() {
        return request -> timelineService.createConcurrentMode(
            request.smId(),
            request.name(),
            Instant.parse(request.startTime()),
            Instant.parse(request.endTime())
        );
    }

    // ==================== Request DTOs ====================

    @JsonInclude(JsonInclude.Include.NON_NULL)
    @JsonClassDescription("Empty request for functions that don't need parameters")
    public record EmptyRequest() {}

    @JsonInclude(JsonInclude.Include.NON_NULL)
    @JsonClassDescription("Request to get an entity by ID")
    public record GetEntityRequest(
        @JsonProperty(required = true, value = "id")
        @JsonPropertyDescription("The ID of the entity to retrieve")
        Long id
    ) {}

    @JsonInclude(JsonInclude.Include.NON_NULL)
    @JsonClassDescription("Request to get SMs for an entity")
    public record GetSMsRequest(
        @JsonProperty(required = true, value = "entityId")
        @JsonPropertyDescription("The ID of the entity whose SMs to retrieve")
        Long entityId
    ) {}

    @JsonInclude(JsonInclude.Include.NON_NULL)
    @JsonClassDescription("Request to get CMs for an SM")
    public record GetCMsRequest(
        @JsonProperty(required = true, value = "smId")
        @JsonPropertyDescription("The ID of the SM whose CMs to retrieve")
        Long smId
    ) {}

    @JsonInclude(JsonInclude.Include.NON_NULL)
    @JsonClassDescription("Request to create a new entity")
    public record CreateEntityRequest(
        @JsonProperty(required = true, value = "name")
        @JsonPropertyDescription("The name of the entity to create")
        String name
    ) {}

    @JsonInclude(JsonInclude.Include.NON_NULL)
    @JsonClassDescription("Request to create a new SM")
    public record CreateSMRequest(
        @JsonProperty(required = true, value = "entityId")
        @JsonPropertyDescription("The ID of the entity to create the SM for")
        Long entityId,

        @JsonProperty(required = true, value = "name")
        @JsonPropertyDescription("The name of the SM")
        String name,

        @JsonProperty(required = true, value = "startTime")
        @JsonPropertyDescription("Start time in ISO-8601 format (e.g., 2024-01-01T10:00:00Z)")
        String startTime,

        @JsonProperty(required = true, value = "endTime")
        @JsonPropertyDescription("End time in ISO-8601 format (e.g., 2024-01-01T10:15:00Z)")
        String endTime
    ) {}

    @JsonInclude(JsonInclude.Include.NON_NULL)
    @JsonClassDescription("Request to create a new CM")
    public record CreateCMRequest(
        @JsonProperty(required = true, value = "smId")
        @JsonPropertyDescription("The ID of the SM to create the CM within")
        Long smId,

        @JsonProperty(required = true, value = "name")
        @JsonPropertyDescription("The name of the CM")
        String name,

        @JsonProperty(required = true, value = "startTime")
        @JsonPropertyDescription("Start time in ISO-8601 format, must be >= parent SM start time")
        String startTime,

        @JsonProperty(required = true, value = "endTime")
        @JsonPropertyDescription("End time in ISO-8601 format, may extend beyond parent SM end time")
        String endTime
    ) {}
}
