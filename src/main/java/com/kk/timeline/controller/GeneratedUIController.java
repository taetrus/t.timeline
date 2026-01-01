package com.kk.timeline.controller;

import com.kk.timeline.dto.UiGenerationDTO.GenerateUiRequest;
import com.kk.timeline.dto.UiGenerationDTO.GenerateUiResponse;
import com.kk.timeline.dto.UiGenerationDTO.UiArtifactResponse;
import com.kk.timeline.service.UiGenerationService;
import com.kk.timeline.service.UiGenerationService.UiArtifact;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/ui")
@RequiredArgsConstructor
@CrossOrigin(origins = "*")
public class GeneratedUIController {

    private final UiGenerationService uiGenerationService;

    @PostMapping("/generate")
    public ResponseEntity<GenerateUiResponse> generate(@RequestBody GenerateUiRequest request) {
        UiArtifact artifact = uiGenerationService.generateUi(request.prompt());
        return ResponseEntity.ok(new GenerateUiResponse(
            artifact.id(),
            artifact.jsx(),
            artifact.createdAt()
        ));
    }

    @GetMapping("/generate/{id}")
    public ResponseEntity<UiArtifactResponse> getArtifact(@PathVariable String id) {
        return uiGenerationService.getArtifact(id)
            .map(this::toResponse)
            .map(ResponseEntity::ok)
            .orElse(ResponseEntity.notFound().build());
    }

    @GetMapping("/generate/latest")
    public ResponseEntity<UiArtifactResponse> getLatestArtifact() {
        return uiGenerationService.getLatestArtifact()
            .map(this::toResponse)
            .map(ResponseEntity::ok)
            .orElse(ResponseEntity.notFound().build());
    }

    private UiArtifactResponse toResponse(UiArtifact artifact) {
        return new UiArtifactResponse(
            artifact.id(),
            artifact.prompt(),
            artifact.jsx(),
            artifact.createdAt()
        );
    }
}
