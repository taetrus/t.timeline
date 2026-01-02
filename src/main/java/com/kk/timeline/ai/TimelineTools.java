package com.kk.timeline.ai;

import com.kk.timeline.domain.CM;
import com.kk.timeline.domain.E;
import com.kk.timeline.domain.SM;
import com.kk.timeline.service.TimelineService;
import lombok.RequiredArgsConstructor;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.List;

@Component
@RequiredArgsConstructor
public class TimelineTools {

    private final TimelineService timelineService;

    @Tool(
        name = "getAllEntities",
        description = "Get all entities in the timeline system"
    )
    public List<E> getAllEntities() {
        return timelineService.getAllEntities();
    }

    @Tool(
        name = "getEntityById",
        description = "Get a specific entity by its ID"
    )
    public E getEntityById(
        @ToolParam(required = true, description = "The ID of the entity to retrieve")
        Long id
    ) {
        return timelineService.getEntityById(id)
            .orElseThrow(() -> new IllegalArgumentException("Entity not found with ID: " + id));
    }

    @Tool(
            name = "getStateMachineById",
            description = "Get a specific state machine by its ID"
    )
    public SM getStateMachineById(
            @ToolParam(required = true, description = "The ID of the state machine to retrieve")
            Long id
    ) {
        return timelineService.getStateMachineById(id)
                .orElseThrow(() -> new IllegalArgumentException("State machine not found with ID: " + id));
    }

    @Tool(
        name = "getStateMachinesForEntity",
        description = "Get all state machines (SM) for a specific entity"
    )
    public List<SM> getStateMachinesForEntity(
        @ToolParam(required = true, description = "The ID of the entity whose SMs to retrieve")
        Long entityId
    ) {
        return timelineService.getStateMachinesForEntity(entityId);
    }

    @Tool(
        name = "getConcurrentModesForStateMachine",
        description = "Get all concurrent modes (CM) for a specific state machine"
    )
    public List<CM> getConcurrentModesForStateMachine(
        @ToolParam(required = true, description = "The ID of the SM whose CMs to retrieve")
        Long smId
    ) {
        return timelineService.getConcurrentModesForStateMachine(smId);
    }

    @Tool(
        name = "createEntity",
        description = "Create a new entity in the timeline system"
    )
    public E createEntity(
        @ToolParam(required = true, description = "The name of the entity to create")
        String name
    ) {
        return timelineService.createEntity(name);
    }

    @Tool(
        name = "createStateMachine",
        description = "Create a new SM for an entity. SMs must be non-overlapping and contiguous within an entity. Time format: ISO-8601 (e.g., 2024-01-01T10:00:00Z)"
    )
    public SM createStateMachine(
        @ToolParam(required = true, description = "The ID of the entity to create the SM for")
        Long entityId,
        @ToolParam(required = true, description = "The name of the SM")
        String name,
        @ToolParam(required = true, description = "Start time in ISO-8601 format (e.g., 2024-01-01T10:00:00Z)")
        String startTime,
        @ToolParam(required = true, description = "End time in ISO-8601 format (e.g., 2024-01-01T10:15:00Z)")
        String endTime
    ) {
        return timelineService.createStateMachine(
            entityId,
            name,
            Instant.parse(startTime),
            Instant.parse(endTime)
        );
    }

    @Tool(
        name = "createConcurrentMode",
        description = "Create a new CM within an SM. CMs must start at or after the SM start time but may extend beyond SM end time. Time format: ISO-8601 (e.g., 2024-01-01T10:00:00Z)"
    )
    public CM createConcurrentMode(
        @ToolParam(required = true, description = "The ID of the SM to create the CM within")
        Long smId,
        @ToolParam(required = true, description = "The name of the CM")
        String name,
        @ToolParam(required = true, description = "Start time in ISO-8601 format, must be >= parent SM start time")
        String startTime,
        @ToolParam(required = true, description = "End time in ISO-8601 format, may extend beyond parent SM end time")
        String endTime
    ) {
        return timelineService.createConcurrentMode(
            smId,
            name,
            Instant.parse(startTime),
            Instant.parse(endTime)
        );
    }
}
