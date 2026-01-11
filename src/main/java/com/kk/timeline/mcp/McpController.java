package com.kk.timeline.mcp;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/mcp")
@RequiredArgsConstructor
@Slf4j
public class McpController {

    private final McpDispatcher dispatcher;

    @PostMapping
    public ResponseEntity<McpResponse> handle(@RequestBody McpRequest request) {
        if (log.isTraceEnabled()) {
            log.trace("MCP request received: id={}, method={}", request.id(), request.method());
        }
        return ResponseEntity.ok(dispatcher.handle(request));
    }
}
