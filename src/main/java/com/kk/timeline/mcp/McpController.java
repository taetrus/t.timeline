package com.kk.timeline.mcp;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Legacy MCP Controller providing a simple JSON-RPC endpoint.
 *
 * This controller is DISABLED by default when Spring AI MCP Server is enabled.
 * The Spring AI MCP Server provides SSE-based transport at /mcp/sse and /mcp/message.
 *
 * To enable this legacy endpoint, set:
 *   spring.ai.mcp.server.enabled=false
 *   app.mcp.legacy.enabled=true
 *
 * @deprecated Use Spring AI MCP Server Boot Starter instead. See TimelineMcpResources,
 *             TimelineMcpPrompts, and McpServerConfiguration for the new implementation.
 */
@RestController
@RequestMapping("/mcp/legacy")
@RequiredArgsConstructor
@Slf4j
@ConditionalOnProperty(name = "app.mcp.legacy.enabled", havingValue = "true", matchIfMissing = false)
@Deprecated(since = "1.0.0", forRemoval = true)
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
