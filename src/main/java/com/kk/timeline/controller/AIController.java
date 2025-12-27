package com.kk.timeline.controller;

import com.kk.timeline.ai.TimelineAIService;
import com.kk.timeline.dto.TimelineDTO.*;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/ai")
@RequiredArgsConstructor
@CrossOrigin(origins = "*")
public class AIController {

    private final TimelineAIService aiService;

    @PostMapping("/chat")
    public ResponseEntity<ChatResponse> chat(@RequestBody ChatRequest request) {
        String response = aiService.chat(request.message());
        return ResponseEntity.ok(new ChatResponse(response));
    }
}
