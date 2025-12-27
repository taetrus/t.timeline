package com.kk.timeline.ai;

import com.kk.timeline.service.TimelineService;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

@Component
@RequiredArgsConstructor
public class ToolRegistry {

    private final TimelineService timelineService;
    private final ObjectMapper objectMapper = new ObjectMapper();
    private final Map<String, ToolDefinition> tools = new HashMap<>();

    public void registerTools() {
        // Get all entities
        tools.put("getAllEntities", new ToolDefinition(
            "getAllEntities",
            "Get all timeline entities (E)",
            (Object input) -> timelineService.getAllEntities(),
            Void.class
        ));

        // Get entity by ID
        tools.put("getEntityById", new ToolDefinition(
            "getEntityById",
            "Get an entity by its ID",
            (Object input) -> {
                @SuppressWarnings("unchecked")
                Map<String, Object> params = (Map<String, Object>) input;
                Long id = ((Number) params.get("id")).longValue();
                return timelineService.getEntityById(id);
            },
            GetEntityByIdRequest.class
        ));

        // Get state machines for entity
        tools.put("getStateMachinesForEntity", new ToolDefinition(
            "getStateMachinesForEntity",
            "Get all state machines (SM) for a specific entity",
            (Object input) -> {
                @SuppressWarnings("unchecked")
                Map<String, Object> params = (Map<String, Object>) input;
                Long eId = ((Number) params.get("entityId")).longValue();
                return timelineService.getStateMachinesForEntity(eId);
            },
            GetStateMachinesRequest.class
        ));

        // Get concurrent modes for state machine
        tools.put("getConcurrentModesForStateMachine", new ToolDefinition(
            "getConcurrentModesForStateMachine",
            "Get all concurrent modes (CM) for a specific state machine",
            (Object input) -> {
                @SuppressWarnings("unchecked")
                Map<String, Object> params = (Map<String, Object>) input;
                Long smId = ((Number) params.get("stateMachineId")).longValue();
                return timelineService.getConcurrentModesForStateMachine(smId);
            },
            GetConcurrentModesRequest.class
        ));

        // Create entity
        tools.put("createEntity", new ToolDefinition(
            "createEntity",
            "Create a new timeline entity",
            (Object input) -> {
                @SuppressWarnings("unchecked")
                Map<String, Object> params = (Map<String, Object>) input;
                String name = (String) params.get("name");
                return timelineService.createEntity(name);
            },
            CreateEntityRequest.class
        ));

        // Create state machine
        tools.put("createStateMachine", new ToolDefinition(
            "createStateMachine",
            "Create a new state machine for an entity",
            (Object input) -> {
                @SuppressWarnings("unchecked")
                Map<String, Object> params = (Map<String, Object>) input;
                Long eId = ((Number) params.get("entityId")).longValue();
                String name = (String) params.get("name");
                String startTime = (String) params.get("startTime");
                String endTime = (String) params.get("endTime");
                return timelineService.createStateMachine(
                    eId,
                    name,
                    Instant.parse(startTime),
                    Instant.parse(endTime)
                );
            },
            CreateStateMachineRequest.class
        ));

        // Create concurrent mode
        tools.put("createConcurrentMode", new ToolDefinition(
            "createConcurrentMode",
            "Create a new concurrent mode for a state machine",
            (Object input) -> {
                @SuppressWarnings("unchecked")
                Map<String, Object> params = (Map<String, Object>) input;
                Long smId = ((Number) params.get("stateMachineId")).longValue();
                String name = (String) params.get("name");
                String startTime = (String) params.get("startTime");
                String endTime = (String) params.get("endTime");
                return timelineService.createConcurrentMode(
                    smId,
                    name,
                    Instant.parse(startTime),
                    Instant.parse(endTime)
                );
            },
            CreateConcurrentModeRequest.class
        ));
    }

    public List<ToolDefinition> getAllTools() {
        if (tools.isEmpty()) {
            registerTools();
        }
        return List.copyOf(tools.values());
    }

    public ToolDefinition getTool(String name) {
        if (tools.isEmpty()) {
            registerTools();
        }
        return tools.get(name);
    }

    // Request DTOs
    public record GetEntityByIdRequest(Long id) {}
    public record GetStateMachinesRequest(Long entityId) {}
    public record GetConcurrentModesRequest(Long stateMachineId) {}
    public record CreateEntityRequest(String name) {}
    public record CreateStateMachineRequest(Long entityId, String name, String startTime, String endTime) {}
    public record CreateConcurrentModeRequest(Long stateMachineId, String name, String startTime, String endTime) {}
}
