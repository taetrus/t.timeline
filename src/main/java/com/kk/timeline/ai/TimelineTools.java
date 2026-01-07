package com.kk.timeline.ai;

import com.kk.timeline.ai.AIResponseDTO.ConcurrentModeDTO;
import com.kk.timeline.ai.AIResponseDTO.EntityDTO;
import com.kk.timeline.ai.AIResponseDTO.StateMachineDTO;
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
import java.time.ZoneOffset;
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
            .withZone(ZoneOffset.UTC)
            .format(now);
        String result = "Current date and time (UTC): " + isoFormat + " (" + humanReadable + ")";
        log.info("getCurrentDateTime returning: {}", result);
        return result;
    }

    // ============ Query Tools ============

    @Tool(
        name = "getAllEntities",
        description = "Get all entities in the timeline system. All timestamps are in UTC."
    )
    public List<EntityDTO> getAllEntities() {
        log.info("Tool invoked: getAllEntities");
        List<E> entities = timelineService.getAllEntities();
        log.info("getAllEntities returning {} entities", entities.size());
        return EntityDTO.fromList(entities);
    }

    @Tool(
        name = "getEntityById",
        description = "Get a specific entity by its ID. All timestamps are in UTC."
    )
    public EntityDTO getEntityById(
        @ToolParam(required = true, description = "The ID of the entity to retrieve")
        Long id
    ) {
        log.info("Tool invoked: getEntityById(id={})", id);
        E entity = timelineService.getEntityById(id)
            .orElseThrow(() -> new IllegalArgumentException("Entity not found with ID: " + id));
        log.info("getEntityById returning entity: {}", entity.getName());
        return EntityDTO.from(entity);
    }

    @Tool(
            name = "getStateMachineById",
            description = "Get a specific state machine by its ID. All timestamps are in UTC."
    )
    public StateMachineDTO getStateMachineById(
            @ToolParam(required = true, description = "The ID of the state machine to retrieve")
            Long id
    ) {
        log.info("Tool invoked: getStateMachineById(id={})", id);
        SM sm = timelineService.getStateMachineById(id)
                .orElseThrow(() -> new IllegalArgumentException("State machine not found with ID: " + id));
        log.info("getStateMachineById returning SM: {}", sm.getName());
        return StateMachineDTO.from(sm);
    }

    @Tool(
        name = "getStateMachinesForEntity",
        description = "Get all state machines (SM) for a specific entity. All timestamps are in UTC."
    )
    public List<StateMachineDTO> getStateMachinesForEntity(
        @ToolParam(required = true, description = "The ID of the entity whose SMs to retrieve")
        Long entityId
    ) {
        log.info("Tool invoked: getStateMachinesForEntity(entityId={})", entityId);
        List<SM> sms = timelineService.getStateMachinesForEntity(entityId);
        log.info("getStateMachinesForEntity returning {} SMs", sms.size());
        return StateMachineDTO.fromList(sms);
    }

    @Tool(
        name = "getConcurrentModesForStateMachine",
        description = "Get all concurrent modes (CM) for a specific state machine. All timestamps are in UTC."
    )
    public List<ConcurrentModeDTO> getConcurrentModesForStateMachine(
        @ToolParam(required = true, description = "The ID of the SM whose CMs to retrieve")
        Long smId
    ) {
        log.info("Tool invoked: getConcurrentModesForStateMachine(smId={})", smId);
        List<CM> cms = timelineService.getConcurrentModesForStateMachine(smId);
        log.info("getConcurrentModesForStateMachine returning {} CMs", cms.size());
        return ConcurrentModeDTO.fromList(cms);
    }

    @Tool(
        name = "createEntity",
        description = "Create a new entity in the timeline system. Optionally specify time bounds in UTC. If SMs are added later, entity bounds will auto-expand to cover them."
    )
    public EntityDTO createEntity(
        @ToolParam(required = true, description = "The name of the entity to create")
        String name,
        @ToolParam(required = false, description = "Start time in ISO-8601 UTC format (optional, will auto-set from first SM)")
        String startTime,
        @ToolParam(required = false, description = "End time in ISO-8601 UTC format (optional, will auto-set from last SM)")
        String endTime
    ) {
        log.info("Tool invoked: createEntity(name={}, startTime={}, endTime={})", name, startTime, endTime);
        E entity;
        if (startTime != null || endTime != null) {
            entity = timelineService.createEntity(
                name,
                startTime != null ? Instant.parse(startTime) : null,
                endTime != null ? Instant.parse(endTime) : null
            );
        } else {
            entity = timelineService.createEntity(name);
        }
        log.info("createEntity created entity with id={}, name={}", entity.getId(), entity.getName());
        return EntityDTO.from(entity);
    }

    @Tool(
        name = "createStateMachine",
        description = "Create a new SM for an entity. SMs must be non-overlapping and contiguous within an entity. Time format: ISO-8601 UTC (e.g., 2024-01-01T10:00:00Z)"
    )
    public StateMachineDTO createStateMachine(
        @ToolParam(required = true, description = "The ID of the entity to create the SM for")
        Long entityId,
        @ToolParam(required = true, description = "The name of the SM")
        String name,
        @ToolParam(required = true, description = "Start time in ISO-8601 UTC format (e.g., 2024-01-01T10:00:00Z)")
        String startTime,
        @ToolParam(required = true, description = "End time in ISO-8601 UTC format (e.g., 2024-01-01T10:15:00Z)")
        String endTime
    ) {
        log.info("Tool invoked: createStateMachine(entityId={}, name={}, startTime={}, endTime={})",
            entityId, name, startTime, endTime);
        SM sm = timelineService.createStateMachine(
            entityId,
            name,
            Instant.parse(startTime),
            Instant.parse(endTime)
        );
        log.info("createStateMachine created SM with id={}, name={}", sm.getId(), sm.getName());
        return StateMachineDTO.from(sm);
    }

    @Tool(
        name = "createConcurrentMode",
        description = "Create a new CM within an SM. CMs must start at or after the SM start time but may extend beyond SM end time. Time format: ISO-8601 UTC (e.g., 2024-01-01T10:00:00Z)"
    )
    public ConcurrentModeDTO createConcurrentMode(
        @ToolParam(required = true, description = "The ID of the SM to create the CM within")
        Long smId,
        @ToolParam(required = true, description = "The name of the CM")
        String name,
        @ToolParam(required = true, description = "Start time in ISO-8601 UTC format, must be >= parent SM start time")
        String startTime,
        @ToolParam(required = true, description = "End time in ISO-8601 UTC format, may extend beyond parent SM end time")
        String endTime
    ) {
        log.info("Tool invoked: createConcurrentMode(smId={}, name={}, startTime={}, endTime={})",
            smId, name, startTime, endTime);
        CM cm = timelineService.createConcurrentMode(
            smId,
            name,
            Instant.parse(startTime),
            Instant.parse(endTime)
        );
        log.info("createConcurrentMode created CM with id={}, name={}", cm.getId(), cm.getName());
        return ConcurrentModeDTO.from(cm);
    }

    // ============ Additional Query Tools ============

    @Tool(
        name = "getEntityByName",
        description = "Find an entity by its name. All timestamps are in UTC."
    )
    public EntityDTO getEntityByName(
        @ToolParam(required = true, description = "The name of the entity to find")
        String name
    ) {
        log.info("Tool invoked: getEntityByName(name={})", name);
        E entity = timelineService.getEntityByName(name)
            .orElseThrow(() -> new IllegalArgumentException("Entity not found with name: " + name));
        log.info("getEntityByName returning entity with id={}", entity.getId());
        return EntityDTO.from(entity);
    }

    @Tool(
        name = "getConcurrentModeById",
        description = "Get a specific concurrent mode by its ID. All timestamps are in UTC."
    )
    public ConcurrentModeDTO getConcurrentModeById(
        @ToolParam(required = true, description = "The ID of the concurrent mode to retrieve")
        Long id
    ) {
        log.info("Tool invoked: getConcurrentModeById(id={})", id);
        CM cm = timelineService.getConcurrentModeById(id)
            .orElseThrow(() -> new IllegalArgumentException("Concurrent mode not found with ID: " + id));
        log.info("getConcurrentModeById returning CM: {}", cm.getName());
        return ConcurrentModeDTO.from(cm);
    }

    @Tool(
        name = "getAllStateMachines",
        description = "Get all state machines across all entities. All timestamps are in UTC."
    )
    public List<StateMachineDTO> getAllStateMachines() {
        log.info("Tool invoked: getAllStateMachines");
        List<SM> sms = timelineService.getAllStateMachines();
        log.info("getAllStateMachines returning {} SMs", sms.size());
        return StateMachineDTO.fromList(sms);
    }

    @Tool(
        name = "getAllConcurrentModes",
        description = "Get all concurrent modes across all state machines. All timestamps are in UTC."
    )
    public List<ConcurrentModeDTO> getAllConcurrentModes() {
        log.info("Tool invoked: getAllConcurrentModes");
        List<CM> cms = timelineService.getAllConcurrentModes();
        log.info("getAllConcurrentModes returning {} CMs", cms.size());
        return ConcurrentModeDTO.fromList(cms);
    }

    @Tool(
        name = "getActiveStateMachinesAt",
        description = "Get state machines that are active at a specific timestamp for an entity. All timestamps are in UTC."
    )
    public List<StateMachineDTO> getActiveStateMachinesAt(
        @ToolParam(required = true, description = "The ID of the entity")
        Long entityId,
        @ToolParam(required = true, description = "The timestamp in ISO-8601 UTC format (e.g., 2024-01-01T10:05:00Z)")
        String timestamp
    ) {
        log.info("Tool invoked: getActiveStateMachinesAt(entityId={}, timestamp={})", entityId, timestamp);
        List<SM> sms = timelineService.getActiveStateMachinesAt(entityId, Instant.parse(timestamp));
        log.info("getActiveStateMachinesAt returning {} SMs", sms.size());
        return StateMachineDTO.fromList(sms);
    }

    @Tool(
        name = "getActiveConcurrentModesAt",
        description = "Get concurrent modes that are active at a specific timestamp for a state machine. All timestamps are in UTC."
    )
    public List<ConcurrentModeDTO> getActiveConcurrentModesAt(
        @ToolParam(required = true, description = "The ID of the state machine")
        Long smId,
        @ToolParam(required = true, description = "The timestamp in ISO-8601 UTC format (e.g., 2024-01-01T10:05:00Z)")
        String timestamp
    ) {
        log.info("Tool invoked: getActiveConcurrentModesAt(smId={}, timestamp={})", smId, timestamp);
        List<CM> cms = timelineService.getActiveConcurrentModesAt(smId, Instant.parse(timestamp));
        log.info("getActiveConcurrentModesAt returning {} CMs", cms.size());
        return ConcurrentModeDTO.fromList(cms);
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
        description = "Update an entity's name and/or time bounds. Time bounds must contain all SMs. All timestamps are in UTC."
    )
    public EntityDTO updateEntity(
        @ToolParam(required = true, description = "The ID of the entity to update")
        Long id,
        @ToolParam(required = false, description = "The new name for the entity (null to keep current)")
        String name,
        @ToolParam(required = false, description = "New start time in ISO-8601 UTC format (null to keep current)")
        String startTime,
        @ToolParam(required = false, description = "New end time in ISO-8601 UTC format (null to keep current)")
        String endTime
    ) {
        log.info("Tool invoked: updateEntity(id={}, name={}, startTime={}, endTime={})", id, name, startTime, endTime);
        E entity;
        if (startTime != null || endTime != null) {
            entity = timelineService.updateEntity(
                id,
                name,
                startTime != null ? Instant.parse(startTime) : null,
                endTime != null ? Instant.parse(endTime) : null
            );
        } else {
            entity = timelineService.updateEntity(id, name);
        }
        log.info("updateEntity updated entity: id={}, name={}", entity.getId(), entity.getName());
        return EntityDTO.from(entity);
    }

    @Tool(
        name = "updateStateMachine",
        description = "Update a state machine's name and/or time range. All timestamps are in UTC."
    )
    public StateMachineDTO updateStateMachine(
        @ToolParam(required = true, description = "The ID of the state machine to update")
        Long id,
        @ToolParam(required = false, description = "The new name (null to keep current)")
        String name,
        @ToolParam(required = false, description = "New start time in ISO-8601 UTC format (null to keep current)")
        String startTime,
        @ToolParam(required = false, description = "New end time in ISO-8601 UTC format (null to keep current)")
        String endTime
    ) {
        log.info("Tool invoked: updateStateMachine(id={}, name={}, startTime={}, endTime={})", id, name, startTime, endTime);
        SM sm = timelineService.updateStateMachine(
            id,
            name,
            startTime != null ? Instant.parse(startTime) : null,
            endTime != null ? Instant.parse(endTime) : null
        );
        log.info("updateStateMachine updated SM: id={}, name={}", sm.getId(), sm.getName());
        return StateMachineDTO.from(sm);
    }

    @Tool(
        name = "updateConcurrentMode",
        description = "Update a concurrent mode's name and/or time range. All timestamps are in UTC."
    )
    public ConcurrentModeDTO updateConcurrentMode(
        @ToolParam(required = true, description = "The ID of the concurrent mode to update")
        Long id,
        @ToolParam(required = false, description = "The new name (null to keep current)")
        String name,
        @ToolParam(required = false, description = "New start time in ISO-8601 UTC format (null to keep current)")
        String startTime,
        @ToolParam(required = false, description = "New end time in ISO-8601 UTC format (null to keep current)")
        String endTime
    ) {
        log.info("Tool invoked: updateConcurrentMode(id={}, name={}, startTime={}, endTime={})", id, name, startTime, endTime);
        CM cm = timelineService.updateConcurrentMode(
            id,
            name,
            startTime != null ? Instant.parse(startTime) : null,
            endTime != null ? Instant.parse(endTime) : null
        );
        log.info("updateConcurrentMode updated CM: id={}, name={}", cm.getId(), cm.getName());
        return ConcurrentModeDTO.from(cm);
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
