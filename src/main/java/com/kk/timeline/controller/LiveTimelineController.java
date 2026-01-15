package com.kk.timeline.controller;

import com.kk.timeline.live.LiveStatus;
import com.kk.timeline.live.LiveTimelineGenerator;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

/**
 * REST controller for live timeline data generation.
 * Provides endpoints for SSE streaming, start/stop/reset controls, and configuration.
 */
@RestController
@RequestMapping("/api/timeline/live")
@RequiredArgsConstructor
@Slf4j
public class LiveTimelineController {

    private final LiveTimelineGenerator generator;

    /**
     * Subscribe to the live event stream (Server-Sent Events).
     */
    @GetMapping(value = "/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter stream() {
        log.info("New SSE stream subscription");
        return generator.subscribe();
    }

    /**
     * Start live data generation.
     */
    @PostMapping("/start")
    public ResponseEntity<LiveStatus> start() {
        log.info("Starting live generation");
        LiveStatus status = generator.start();
        return ResponseEntity.ok(status);
    }

    /**
     * Stop live data generation.
     */
    @PostMapping("/stop")
    public ResponseEntity<LiveStatus> stop() {
        log.info("Stopping live generation");
        LiveStatus status = generator.stop();
        return ResponseEntity.ok(status);
    }

    /**
     * Reset: stop generation and delete all live-generated data.
     */
    @PostMapping("/reset")
    public ResponseEntity<LiveStatus> reset() {
        log.info("Resetting live generation");
        LiveStatus status = generator.reset();
        return ResponseEntity.ok(status);
    }

    /**
     * Get current generation status.
     */
    @GetMapping("/status")
    public ResponseEntity<LiveStatus> status() {
        return ResponseEntity.ok(generator.getStatus());
    }

    /**
     * Set the speed multiplier for compressed time.
     * @param multiplier Speed multiplier (1-100, default 10)
     */
    @PutMapping("/speed")
    public ResponseEntity<LiveStatus> setSpeed(@RequestParam double multiplier) {
        log.info("Setting speed multiplier to {}", multiplier);
        generator.setSpeedMultiplier(multiplier);
        return ResponseEntity.ok(generator.getStatus());
    }
}
