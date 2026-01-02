package com.kk.timeline.ai;

import com.kk.timeline.domain.CM;
import com.kk.timeline.domain.E;
import com.kk.timeline.domain.SM;
import com.kk.timeline.service.TimelineService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;

@Slf4j
@Component
@RequiredArgsConstructor
public class TimelineTools {

    private final TimelineService timelineService;

    // ============ System Tools ============

    @Tool(
        name = "getCurrentDateTime",
        description = "Get the current server date and time. Use this to know what the current date is. The year 2026 is correct - this is the actual current year."
    )
    public String getCurrentDateTime() {
        log.info("Tool invoked: getCurrentDateTime");
        Instant now = Instant.now();
        String isoFormat = now.toString();
        String humanReadable = DateTimeFormatter.ofPattern("EEEE, MMMM d, yyyy 'at' HH:mm:ss z")
            .withZone(ZoneId.of("UTC"))
            .format(now);
        String result = "Current date and time: " + isoFormat + " (" + humanReadable + ")";
        log.info("getCurrentDateTime returning: {}", result);
        return result;
    }

    // ============ Query Tools ============

    @Tool(
        name = "getAllEntities",
        description = "Get all entities in the timeline system"
    )
    public List<E> getAllEntities() {
        log.info("Tool invoked: getAllEntities");
        List<E> result = timelineService.getAllEntities();
        log.info("getAllEntities returning {} entities", result.size());
        return result;
    }

    @Tool(
        name = "getEntityById",
        description = "Get a specific entity by its ID"
    )
    public E getEntityById(
        @ToolParam(required = true, description = "The ID of the entity to retrieve")
        Long id
    ) {
        log.info("Tool invoked: getEntityById(id={})", id);
        E result = timelineService.getEntityById(id)
            .orElseThrow(() -> new IllegalArgumentException("Entity not found with ID: " + id));
        log.info("getEntityById returning entity: {}", result.getName());
        return result;
    }

    @Tool(
            name = "getStateMachineById",
            description = "Get a specific state machine by its ID"
    )
    public SM getStateMachineById(
            @ToolParam(required = true, description = "The ID of the state machine to retrieve")
            Long id
    ) {
        log.info("Tool invoked: getStateMachineById(id={})", id);
        SM result = timelineService.getStateMachineById(id)
                .orElseThrow(() -> new IllegalArgumentException("State machine not found with ID: " + id));
        log.info("getStateMachineById returning SM: {}", result.getName());
        return result;
    }

    @Tool(
        name = "getStateMachinesForEntity",
        description = "Get all state machines (SM) for a specific entity"
    )
    public List<SM> getStateMachinesForEntity(
        @ToolParam(required = true, description = "The ID of the entity whose SMs to retrieve")
        Long entityId
    ) {
        log.info("Tool invoked: getStateMachinesForEntity(entityId={})", entityId);
        List<SM> result = timelineService.getStateMachinesForEntity(entityId);
        log.info("getStateMachinesForEntity returning {} SMs", result.size());
        return result;
    }

    @Tool(
        name = "getConcurrentModesForStateMachine",
        description = "Get all concurrent modes (CM) for a specific state machine"
    )
    public List<CM> getConcurrentModesForStateMachine(
        @ToolParam(required = true, description = "The ID of the SM whose CMs to retrieve")
        Long smId
    ) {
        log.info("Tool invoked: getConcurrentModesForStateMachine(smId={})", smId);
        List<CM> result = timelineService.getConcurrentModesForStateMachine(smId);
        log.info("getConcurrentModesForStateMachine returning {} CMs", result.size());
        return result;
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
        log.info("Tool invoked: createEntity(name={}, startTime={}, endTime={})", name, startTime, endTime);
        E result;
        if (startTime != null || endTime != null) {
            result = timelineService.createEntity(
                name,
                startTime != null ? Instant.parse(startTime) : null,
                endTime != null ? Instant.parse(endTime) : null
            );
        } else {
            result = timelineService.createEntity(name);
        }
        log.info("createEntity created entity with id={}, name={}", result.getId(), result.getName());
        return result;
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
        log.info("Tool invoked: createStateMachine(entityId={}, name={}, startTime={}, endTime={})",
            entityId, name, startTime, endTime);
        SM result = timelineService.createStateMachine(
            entityId,
            name,
            Instant.parse(startTime),
            Instant.parse(endTime)
        );
        log.info("createStateMachine created SM with id={}, name={}", result.getId(), result.getName());
        return result;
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
        log.info("Tool invoked: createConcurrentMode(smId={}, name={}, startTime={}, endTime={})",
            smId, name, startTime, endTime);
        CM result = timelineService.createConcurrentMode(
            smId,
            name,
            Instant.parse(startTime),
            Instant.parse(endTime)
        );
        log.info("createConcurrentMode created CM with id={}, name={}", result.getId(), result.getName());
        return result;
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
        log.info("Tool invoked: getEntityByName(name={})", name);
        E result = timelineService.getEntityByName(name)
            .orElseThrow(() -> new IllegalArgumentException("Entity not found with name: " + name));
        log.info("getEntityByName returning entity with id={}", result.getId());
        return result;
    }

    @Tool(
        name = "getConcurrentModeById",
        description = "Get a specific concurrent mode by its ID"
    )
    public CM getConcurrentModeById(
        @ToolParam(required = true, description = "The ID of the concurrent mode to retrieve")
        Long id
    ) {
        log.info("Tool invoked: getConcurrentModeById(id={})", id);
        CM result = timelineService.getConcurrentModeById(id)
            .orElseThrow(() -> new IllegalArgumentException("Concurrent mode not found with ID: " + id));
        log.info("getConcurrentModeById returning CM: {}", result.getName());
        return result;
    }

    @Tool(
        name = "getAllStateMachines",
        description = "Get all state machines across all entities"
    )
    public List<SM> getAllStateMachines() {
        log.info("Tool invoked: getAllStateMachines");
        List<SM> result = timelineService.getAllStateMachines();
        log.info("getAllStateMachines returning {} SMs", result.size());
        return result;
    }

    @Tool(
        name = "getAllConcurrentModes",
        description = "Get all concurrent modes across all state machines"
    )
    public List<CM> getAllConcurrentModes() {
        log.info("Tool invoked: getAllConcurrentModes");
        List<CM> result = timelineService.getAllConcurrentModes();
        log.info("getAllConcurrentModes returning {} CMs", result.size());
        return result;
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
        log.info("Tool invoked: getActiveStateMachinesAt(entityId={}, timestamp={})", entityId, timestamp);
        List<SM> result = timelineService.getActiveStateMachinesAt(entityId, Instant.parse(timestamp));
        log.info("getActiveStateMachinesAt returning {} SMs", result.size());
        return result;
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
        log.info("Tool invoked: getActiveConcurrentModesAt(smId={}, timestamp={})", smId, timestamp);
        List<CM> result = timelineService.getActiveConcurrentModesAt(smId, Instant.parse(timestamp));
        log.info("getActiveConcurrentModesAt returning {} CMs", result.size());
        return result;
    }

    @Tool(
        name = "countEntities",
        description = "Get the total count of entities in the system"
    )
    public long countEntities() {
        log.info("Tool invoked: countEntities");
        long result = timelineService.countEntities();
        log.info("countEntities returning {}", result);
        return result;
    }

    @Tool(
        name = "countStateMachines",
        description = "Get the total count of state machines in the system"
    )
    public long countStateMachines() {
        log.info("Tool invoked: countStateMachines");
        long result = timelineService.countStateMachines();
        log.info("countStateMachines returning {}", result);
        return result;
    }

    @Tool(
        name = "countConcurrentModes",
        description = "Get the total count of concurrent modes in the system"
    )
    public long countConcurrentModes() {
        log.info("Tool invoked: countConcurrentModes");
        long result = timelineService.countConcurrentModes();
        log.info("countConcurrentModes returning {}", result);
        return result;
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
        log.info("Tool invoked: updateEntity(id={}, name={}, startTime={}, endTime={})", id, name, startTime, endTime);
        E result;
        if (startTime != null || endTime != null) {
            result = timelineService.updateEntity(
                id,
                name,
                startTime != null ? Instant.parse(startTime) : null,
                endTime != null ? Instant.parse(endTime) : null
            );
        } else {
            result = timelineService.updateEntity(id, name);
        }
        log.info("updateEntity updated entity: id={}, name={}", result.getId(), result.getName());
        return result;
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
        log.info("Tool invoked: updateStateMachine(id={}, name={}, startTime={}, endTime={})", id, name, startTime, endTime);
        SM result = timelineService.updateStateMachine(
            id,
            name,
            startTime != null ? Instant.parse(startTime) : null,
            endTime != null ? Instant.parse(endTime) : null
        );
        log.info("updateStateMachine updated SM: id={}, name={}", result.getId(), result.getName());
        return result;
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
        log.info("Tool invoked: updateConcurrentMode(id={}, name={}, startTime={}, endTime={})", id, name, startTime, endTime);
        CM result = timelineService.updateConcurrentMode(
            id,
            name,
            startTime != null ? Instant.parse(startTime) : null,
            endTime != null ? Instant.parse(endTime) : null
        );
        log.info("updateConcurrentMode updated CM: id={}, name={}", result.getId(), result.getName());
        return result;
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
        log.info("Tool invoked: deleteEntity(id={})", id);
        timelineService.deleteEntity(id);
        log.info("deleteEntity deleted entity with id={}", id);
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
        log.info("Tool invoked: deleteStateMachine(id={})", id);
        timelineService.deleteStateMachine(id);
        log.info("deleteStateMachine deleted SM with id={}", id);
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
        log.info("Tool invoked: deleteConcurrentMode(id={})", id);
        timelineService.deleteConcurrentMode(id);
        log.info("deleteConcurrentMode deleted CM with id={}", id);
        return "Concurrent mode " + id + " has been deleted successfully";
    }
}
