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
        description = "Create a new entity in the timeline system. Optionally specify time bounds. If SMs are added later, entity bounds will auto-expand to cover them."
    )
    public E createEntity(
        @ToolParam(required = true, description = "The name of the entity to create")
        String name,
        @ToolParam(required = false, description = "Start time in ISO-8601 format (optional, will auto-set from first SM)")
        String startTime,
        @ToolParam(required = false, description = "End time in ISO-8601 format (optional, will auto-set from last SM)")
        String endTime
    ) {
        if (startTime != null || endTime != null) {
            return timelineService.createEntity(
                name,
                startTime != null ? Instant.parse(startTime) : null,
                endTime != null ? Instant.parse(endTime) : null
            );
        }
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

    // ============ Additional Query Tools ============

    @Tool(
        name = "getEntityByName",
        description = "Find an entity by its name"
    )
    public E getEntityByName(
        @ToolParam(required = true, description = "The name of the entity to find")
        String name
    ) {
        return timelineService.getEntityByName(name)
            .orElseThrow(() -> new IllegalArgumentException("Entity not found with name: " + name));
    }

    @Tool(
        name = "getConcurrentModeById",
        description = "Get a specific concurrent mode by its ID"
    )
    public CM getConcurrentModeById(
        @ToolParam(required = true, description = "The ID of the concurrent mode to retrieve")
        Long id
    ) {
        return timelineService.getConcurrentModeById(id)
            .orElseThrow(() -> new IllegalArgumentException("Concurrent mode not found with ID: " + id));
    }

    @Tool(
        name = "getAllStateMachines",
        description = "Get all state machines across all entities"
    )
    public List<SM> getAllStateMachines() {
        return timelineService.getAllStateMachines();
    }

    @Tool(
        name = "getAllConcurrentModes",
        description = "Get all concurrent modes across all state machines"
    )
    public List<CM> getAllConcurrentModes() {
        return timelineService.getAllConcurrentModes();
    }

    @Tool(
        name = "getActiveStateMachinesAt",
        description = "Get state machines that are active at a specific timestamp for an entity"
    )
    public List<SM> getActiveStateMachinesAt(
        @ToolParam(required = true, description = "The ID of the entity")
        Long entityId,
        @ToolParam(required = true, description = "The timestamp in ISO-8601 format (e.g., 2024-01-01T10:05:00Z)")
        String timestamp
    ) {
        return timelineService.getActiveStateMachinesAt(entityId, Instant.parse(timestamp));
    }

    @Tool(
        name = "getActiveConcurrentModesAt",
        description = "Get concurrent modes that are active at a specific timestamp for a state machine"
    )
    public List<CM> getActiveConcurrentModesAt(
        @ToolParam(required = true, description = "The ID of the state machine")
        Long smId,
        @ToolParam(required = true, description = "The timestamp in ISO-8601 format (e.g., 2024-01-01T10:05:00Z)")
        String timestamp
    ) {
        return timelineService.getActiveConcurrentModesAt(smId, Instant.parse(timestamp));
    }

    @Tool(
        name = "countEntities",
        description = "Get the total count of entities in the system"
    )
    public long countEntities() {
        return timelineService.countEntities();
    }

    @Tool(
        name = "countStateMachines",
        description = "Get the total count of state machines in the system"
    )
    public long countStateMachines() {
        return timelineService.countStateMachines();
    }

    @Tool(
        name = "countConcurrentModes",
        description = "Get the total count of concurrent modes in the system"
    )
    public long countConcurrentModes() {
        return timelineService.countConcurrentModes();
    }

    // ============ Update Tools ============

    @Tool(
        name = "updateEntity",
        description = "Update an entity's name and/or time bounds. Time bounds must contain all SMs (startTime <= first SM, endTime >= last SM)."
    )
    public E updateEntity(
        @ToolParam(required = true, description = "The ID of the entity to update")
        Long id,
        @ToolParam(required = false, description = "The new name for the entity (null to keep current)")
        String name,
        @ToolParam(required = false, description = "New start time in ISO-8601 format (null to keep current)")
        String startTime,
        @ToolParam(required = false, description = "New end time in ISO-8601 format (null to keep current)")
        String endTime
    ) {
        if (startTime != null || endTime != null) {
            return timelineService.updateEntity(
                id,
                name,
                startTime != null ? Instant.parse(startTime) : null,
                endTime != null ? Instant.parse(endTime) : null
            );
        }
        return timelineService.updateEntity(id, name);
    }

    @Tool(
        name = "updateStateMachine",
        description = "Update a state machine's name and/or time range. Time format: ISO-8601 (e.g., 2024-01-01T10:00:00Z)"
    )
    public SM updateStateMachine(
        @ToolParam(required = true, description = "The ID of the state machine to update")
        Long id,
        @ToolParam(required = false, description = "The new name (null to keep current)")
        String name,
        @ToolParam(required = false, description = "New start time in ISO-8601 format (null to keep current)")
        String startTime,
        @ToolParam(required = false, description = "New end time in ISO-8601 format (null to keep current)")
        String endTime
    ) {
        return timelineService.updateStateMachine(
            id,
            name,
            startTime != null ? Instant.parse(startTime) : null,
            endTime != null ? Instant.parse(endTime) : null
        );
    }

    @Tool(
        name = "updateConcurrentMode",
        description = "Update a concurrent mode's name and/or time range. Time format: ISO-8601 (e.g., 2024-01-01T10:00:00Z)"
    )
    public CM updateConcurrentMode(
        @ToolParam(required = true, description = "The ID of the concurrent mode to update")
        Long id,
        @ToolParam(required = false, description = "The new name (null to keep current)")
        String name,
        @ToolParam(required = false, description = "New start time in ISO-8601 format (null to keep current)")
        String startTime,
        @ToolParam(required = false, description = "New end time in ISO-8601 format (null to keep current)")
        String endTime
    ) {
        return timelineService.updateConcurrentMode(
            id,
            name,
            startTime != null ? Instant.parse(startTime) : null,
            endTime != null ? Instant.parse(endTime) : null
        );
    }

    // ============ Delete Tools ============

    @Tool(
        name = "deleteEntity",
        description = "Delete an entity and all its state machines and concurrent modes"
    )
    public String deleteEntity(
        @ToolParam(required = true, description = "The ID of the entity to delete")
        Long id
    ) {
        timelineService.deleteEntity(id);
        return "Entity " + id + " and all its SMs and CMs have been deleted successfully";
    }

    @Tool(
        name = "deleteStateMachine",
        description = "Delete a state machine and all its concurrent modes"
    )
    public String deleteStateMachine(
        @ToolParam(required = true, description = "The ID of the state machine to delete")
        Long id
    ) {
        timelineService.deleteStateMachine(id);
        return "State machine " + id + " and all its CMs have been deleted successfully";
    }

    @Tool(
        name = "deleteConcurrentMode",
        description = "Delete a concurrent mode"
    )
    public String deleteConcurrentMode(
        @ToolParam(required = true, description = "The ID of the concurrent mode to delete")
        Long id
    ) {
        timelineService.deleteConcurrentMode(id);
        return "Concurrent mode " + id + " has been deleted successfully";
    }
}
