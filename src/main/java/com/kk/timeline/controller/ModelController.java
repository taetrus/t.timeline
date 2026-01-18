package com.kk.timeline.controller;

import com.kk.timeline.dto.ModelDTO.AvailableModel;
import com.kk.timeline.dto.ModelDTO.ChangeModelRequest;
import com.kk.timeline.dto.ModelDTO.ModelStatus;
import com.kk.timeline.service.ModelService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * REST controller for model management.
 * Provides endpoints for viewing and selecting AI models.
 */
@RestController
@RequestMapping("/api/models")
@RequiredArgsConstructor
@Slf4j
public class ModelController {

    private final ModelService modelService;

    /**
     * Get current model status including available models.
     * GET /api/models
     */
    @GetMapping
    public ResponseEntity<ModelStatus> getStatus() {
        log.debug("Getting model status");
        ModelStatus status = modelService.getStatus();
        return ResponseEntity.ok(status);
    }

    /**
     * Get list of available models only.
     * GET /api/models/available
     */
    @GetMapping("/available")
    public ResponseEntity<List<AvailableModel>> getAvailableModels() {
        log.debug("Getting available models");
        List<AvailableModel> models = modelService.getAvailableModels();
        return ResponseEntity.ok(models);
    }

    /**
     * Select/change the current model.
     * POST /api/models/select
     */
    @PostMapping("/select")
    public ResponseEntity<ModelStatus> selectModel(@RequestBody ChangeModelRequest request) {
        log.info("Selecting model: {}", request.modelId());

        if (request.modelId() == null || request.modelId().isBlank()) {
            return ResponseEntity.badRequest().build();
        }

        try {
            modelService.setCurrentModel(request.modelId());
            ModelStatus status = modelService.getStatus();
            return ResponseEntity.ok(status);
        } catch (IllegalArgumentException e) {
            log.warn("Invalid model selection: {}", e.getMessage());
            return ResponseEntity.badRequest().build();
        }
    }

    /**
     * Refresh the available models cache.
     * POST /api/models/refresh
     */
    @PostMapping("/refresh")
    public ResponseEntity<ModelStatus> refreshModels() {
        log.info("Refreshing models cache");
        modelService.invalidateCache();
        modelService.getAvailableModels(); // Force refresh
        ModelStatus status = modelService.getStatus();
        return ResponseEntity.ok(status);
    }
}
