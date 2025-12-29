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
import org.springframework.ai.model.function.FunctionCallback;
import org.springframework.ai.model.function.FunctionCallbackWrapper;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Instant;
import java.util.List;

/**
 * Spring AI Function Calling definitions for Timeline operations.
 * These functions can be invoked by the LLM to query and manipulate timeline data.
 *
 * Using FunctionCallback with explicit names to ensure LLM compatibility.
 */
@Configuration
@RequiredArgsConstructor
public class TimelineFunctions {

    private final TimelineService timelineService;

    // ==================== Query Functions ====================

    @Bean
    public FunctionCallback getAllEntities() {
        return FunctionCallbackWrapper.builder(new java.util.function.Function<EmptyRequest, List<E>>() {
            @Override
            public List<E> apply(EmptyRequest request) {
                return timelineService.getAllEntities();
            }
        })
        .withName("getAllEntities")
        .withDescription("Get all entities in the timeline system")
        .withInputType(EmptyRequest.class)
        .build();
    }

    @Bean
    public FunctionCallback getEntityById() {
        return FunctionCallbackWrapper.builder(new java.util.function.Function<GetEntityRequest, E>() {
            @Override
            public E apply(GetEntityRequest request) {
                return timelineService.getEntityById(request.id())
                    .orElseThrow(() -> new IllegalArgumentException("Entity not found with ID: " + request.id()));
            }
        })
        .withName("getEntityById")
        .withDescription("Get a specific entity by its ID")
        .withInputType(GetEntityRequest.class)
        .build();
    }

    @Bean
    public FunctionCallback getStateMachinesForEntity() {
        return FunctionCallbackWrapper.builder(new java.util.function.Function<GetSMsRequest, List<SM>>() {
            @Override
            public List<SM> apply(GetSMsRequest request) {
                return timelineService.getStateMachinesForEntity(request.entityId());
            }
        })
        .withName("getStateMachinesForEntity")
        .withDescription("Get all SMs for a specific entity")
        .withInputType(GetSMsRequest.class)
        .build();
    }

    @Bean
    public FunctionCallback getConcurrentModesForStateMachine() {
        return FunctionCallbackWrapper.builder(new java.util.function.Function<GetCMsRequest, List<CM>>() {
            @Override
            public List<CM> apply(GetCMsRequest request) {
                return timelineService.getConcurrentModesForStateMachine(request.smId());
            }
        })
        .withName("getConcurrentModesForStateMachine")
        .withDescription("Get all CMs for a specific SM")
        .withInputType(GetCMsRequest.class)
        .build();
    }

    // ==================== Create Functions ====================

    @Bean
    public FunctionCallback createEntity() {
        return FunctionCallbackWrapper.builder(new java.util.function.Function<CreateEntityRequest, E>() {
            @Override
            public E apply(CreateEntityRequest request) {
                return timelineService.createEntity(request.name());
            }
        })
        .withName("createEntity")
        .withDescription("Create a new entity in the timeline system")
        .withInputType(CreateEntityRequest.class)
        .build();
    }

    @Bean
    public FunctionCallback createStateMachine() {
        return FunctionCallbackWrapper.builder(new java.util.function.Function<CreateSMRequest, SM>() {
            @Override
            public SM apply(CreateSMRequest request) {
                return timelineService.createStateMachine(
                    request.entityId(),
                    request.name(),
                    Instant.parse(request.startTime()),
                    Instant.parse(request.endTime())
                );
            }
        })
        .withName("createStateMachine")
        .withDescription("Create a new SM for an entity. SMs must be non-overlapping and contiguous within an entity. Time format: ISO-8601 (e.g., 2024-01-01T10:00:00Z)")
        .withInputType(CreateSMRequest.class)
        .build();
    }

    @Bean
    public FunctionCallback createConcurrentMode() {
        return FunctionCallbackWrapper.builder(new java.util.function.Function<CreateCMRequest, CM>() {
            @Override
            public CM apply(CreateCMRequest request) {
                return timelineService.createConcurrentMode(
                    request.smId(),
                    request.name(),
                    Instant.parse(request.startTime()),
                    Instant.parse(request.endTime())
                );
            }
        })
        .withName("createConcurrentMode")
        .withDescription("Create a new CM within an SM. CMs must start at or after the SM start time but may extend beyond SM end time. Time format: ISO-8601 (e.g., 2024-01-01T10:00:00Z)")
        .withInputType(CreateCMRequest.class)
        .build();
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
