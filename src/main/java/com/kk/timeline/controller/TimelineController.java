package com.kk.timeline.controller;

import com.kk.timeline.domain.CM;
import com.kk.timeline.domain.EM;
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

    @GetMapping("/ems")
    public ResponseEntity<List<EMResponse>> getAllEMs() {
        List<EM> ems = timelineService.getAllEMs();
        List<EMResponse> response = ems.stream()
            .map(this::toEMResponse)
            .collect(Collectors.toList());
        return ResponseEntity.ok(response);
    }

    @GetMapping("/ems/{id}")
    public ResponseEntity<EMResponse> getEMById(@PathVariable Long id) {
        return timelineService.getEMById(id)
            .map(this::toEMResponse)
            .map(ResponseEntity::ok)
            .orElse(ResponseEntity.notFound().build());
    }

    @PostMapping("/ems")
    public ResponseEntity<EMResponse> createEM(@RequestBody CreateEMRequest request) {
        EM em = timelineService.createEM(request.name());
        return ResponseEntity.ok(toEMResponse(em));
    }

    @GetMapping("/sms/{id}")
    public ResponseEntity<SMResponse> getSMById(@PathVariable Long id) {
        return timelineService.getSMById(id)
            .map(this::toSMResponse)
            .map(ResponseEntity::ok)
            .orElse(ResponseEntity.notFound().build());
    }

    @PostMapping("/sms")
    public ResponseEntity<SMResponse> createSM(@RequestBody CreateSMRequest request) {
        SM sm = timelineService.createSM(
            request.emId(),
            request.name(),
            request.startTime(),
            request.endTime()
        );
        return ResponseEntity.ok(toSMResponse(sm));
    }

    @GetMapping("/cms/{id}")
    public ResponseEntity<CMResponse> getCMById(@PathVariable Long id) {
        return timelineService.getCMById(id)
            .map(this::toCMResponse)
            .map(ResponseEntity::ok)
            .orElse(ResponseEntity.notFound().build());
    }

    @PostMapping("/cms")
    public ResponseEntity<CMResponse> createCM(@RequestBody CreateCMRequest request) {
        CM cm = timelineService.createCM(
            request.smId(),
            request.name(),
            request.startTime(),
            request.endTime()
        );
        return ResponseEntity.ok(toCMResponse(cm));
    }

    private EMResponse toEMResponse(EM em) {
        List<SM> sms = timelineService.getSMsForEM(em.getId());
        List<SMResponse> smResponses = sms.stream()
            .map(this::toSMResponse)
            .collect(Collectors.toList());
        return new EMResponse(em.getId(), em.getName(), smResponses);
    }

    private SMResponse toSMResponse(SM sm) {
        List<CM> cms = timelineService.getCMsForSM(sm.getId());
        List<CMResponse> cmResponses = cms.stream()
            .map(this::toCMResponse)
            .collect(Collectors.toList());
        return new SMResponse(
            sm.getId(),
            sm.getEmId(),
            sm.getName(),
            sm.getStartTime(),
            sm.getEndTime(),
            cmResponses
        );
    }

    private CMResponse toCMResponse(CM cm) {
        return new CMResponse(
            cm.getId(),
            cm.getSmId(),
            cm.getName(),
            cm.getStartTime(),
            cm.getEndTime()
        );
    }
}
