package com.kk.timeline.controller;

import com.kk.timeline.domain.CM;
import com.kk.timeline.domain.E;
import com.kk.timeline.domain.SM;
import com.kk.timeline.dto.TimelineDTO.*;
import com.kk.timeline.service.TimelineService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/timeline")
@RequiredArgsConstructor
@CrossOrigin(origins = "*")
public class TimelineController {

    private final TimelineService timelineService;

    @GetMapping("/entities")
    public ResponseEntity<List<EntityResponse>> getAllEntities() {
        List<E> entities = timelineService.getAllEntities();
        List<EntityResponse> response = entities.stream()
            .map(this::toEntityResponse)
            .collect(Collectors.toList());
        return ResponseEntity.ok(response);
    }

    @GetMapping("/entities/{id}")
    public ResponseEntity<EntityResponse> getEntityById(@PathVariable Long id) {
        return timelineService.getEntityById(id)
            .map(this::toEntityResponse)
            .map(ResponseEntity::ok)
            .orElse(ResponseEntity.notFound().build());
    }

    @PostMapping("/entities")
    public ResponseEntity<EntityResponse> createEntity(@RequestBody CreateEntityRequest request) {
        E entity = timelineService.createEntity(request.name());
        return ResponseEntity.ok(toEntityResponse(entity));
    }

    @GetMapping("/state-machines/{id}")
    public ResponseEntity<StateMachineResponse> getStateMachineById(@PathVariable Long id) {
        return timelineService.getStateMachineById(id)
            .map(this::toStateMachineResponse)
            .map(ResponseEntity::ok)
            .orElse(ResponseEntity.notFound().build());
    }

    @PostMapping("/state-machines")
    public ResponseEntity<StateMachineResponse> createStateMachine(@RequestBody CreateStateMachineRequest request) {
        SM sm = timelineService.createStateMachine(
            request.entityId(),
            request.name(),
            request.startTime(),
            request.endTime()
        );
        return ResponseEntity.ok(toStateMachineResponse(sm));
    }

    @GetMapping("/concurrent-modes/{id}")
    public ResponseEntity<ConcurrentModeResponse> getConcurrentModeById(@PathVariable Long id) {
        return timelineService.getConcurrentModeById(id)
            .map(this::toConcurrentModeResponse)
            .map(ResponseEntity::ok)
            .orElse(ResponseEntity.notFound().build());
    }

    @PostMapping("/concurrent-modes")
    public ResponseEntity<ConcurrentModeResponse> createConcurrentMode(@RequestBody CreateConcurrentModeRequest request) {
        CM cm = timelineService.createConcurrentMode(
            request.stateMachineId(),
            request.name(),
            request.startTime(),
            request.endTime()
        );
        return ResponseEntity.ok(toConcurrentModeResponse(cm));
    }

    private EntityResponse toEntityResponse(E entity) {
        List<SM> sms = timelineService.getStateMachinesForEntity(entity.getId());
        List<StateMachineResponse> smResponses = sms.stream()
            .map(this::toStateMachineResponse)
            .collect(Collectors.toList());
        return new EntityResponse(entity.getId(), entity.getName(), smResponses);
    }

    private StateMachineResponse toStateMachineResponse(SM sm) {
        List<CM> cms = timelineService.getConcurrentModesForStateMachine(sm.getId());
        List<ConcurrentModeResponse> cmResponses = cms.stream()
            .map(this::toConcurrentModeResponse)
            .collect(Collectors.toList());
        return new StateMachineResponse(
            sm.getId(),
            sm.getEId(),
            sm.getName(),
            sm.getStartTime(),
            sm.getEndTime(),
            cmResponses
        );
    }

    private ConcurrentModeResponse toConcurrentModeResponse(CM cm) {
        return new ConcurrentModeResponse(
            cm.getId(),
            cm.getSmId(),
            cm.getName(),
            cm.getStartTime(),
            cm.getEndTime()
        );
    }
}
