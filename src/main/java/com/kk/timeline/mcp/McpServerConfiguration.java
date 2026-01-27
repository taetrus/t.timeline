package com.kk.timeline.mcp;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.kk.timeline.ai.TimelineConfigTools;
import com.kk.timeline.ai.TimelineTools;
import io.modelcontextprotocol.json.jackson.JacksonMcpJsonMapper;
import io.modelcontextprotocol.server.transport.WebMvcSseServerTransportProvider;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.ai.tool.ToolCallbackProvider;
import org.springframework.ai.tool.method.MethodToolCallbackProvider;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;
import org.springframework.web.servlet.function.RouterFunction;
import org.springframework.web.servlet.function.ServerResponse;

import java.time.Duration;

/**
 * Spring AI MCP Server Configuration.
 *
 * This configuration class sets up the MCP server with all timeline tools.
 * The Spring AI MCP Server Boot Starter automatically:
 * - Discovers ToolCallbackProvider beans and converts them to MCP tools
 * - Discovers SyncResourceSpecification beans and registers them as MCP resources
 * - Discovers SyncPromptSpecification beans and registers them as MCP prompts
 * - Creates WebMvcSseServerTransportProvider for HTTP transport
 *
 * MCP Endpoints (auto-configured by Spring AI):
 * - GET /sse - SSE connection endpoint
 * - POST /mcp/message - Message endpoint for MCP JSON-RPC requests
 *
 * Available MCP Features:
 * - Tools: 37 tools (30 data CRUD + 7 visualization config)
 * - Resources: 12 resources (timeline data access via URIs)
 * - Prompts: 8 prompts (system prompt + specialized analysis prompts)
 */
@Configuration
@RequiredArgsConstructor
@Slf4j
public class McpServerConfiguration {

    private final TimelineTools timelineTools;
    private final TimelineConfigTools timelineConfigTools;

    /**
     * Primary ToolCallbackProvider that exposes all timeline tools to the MCP server.
     *
     * Spring AI MCP Server Boot Starter automatically discovers this bean and:
     * 1. Converts all @Tool methods to MCP tool specifications
     * 2. Registers them with the MCP server
     * 3. Handles tool invocation requests from MCP clients
     */
    @Bean
    @Primary
    public ToolCallbackProvider timelineToolCallbackProvider() {
        log.info("Registering Timeline tools with MCP server");
        ToolCallbackProvider provider = MethodToolCallbackProvider.builder()
            .toolObjects(timelineTools, timelineConfigTools)
            .build();

        // Log all registered tools
        ToolCallback[] callbacks = provider.getToolCallbacks();
        log.info("Registered {} tools with MCP server", callbacks.length);
        for (ToolCallback callback : callbacks) {
            log.debug("  - {}: {}", callback.getToolDefinition().name(),
                callback.getToolDefinition().description());
        }

        return provider;
    }

    /**
     * Creates the WebMVC SSE transport provider for MCP.
     *
     * This transport handles the SSE connection and message endpoints.
     */
    @Bean
    public WebMvcSseServerTransportProvider webMvcSseServerTransportProvider(ObjectMapper objectMapper) {
        log.info("Creating WebMvcSseServerTransportProvider for MCP SSE transport");
        JacksonMcpJsonMapper jsonMapper = new JacksonMcpJsonMapper(objectMapper);
        return WebMvcSseServerTransportProvider.builder()
            .jsonMapper(jsonMapper)
            .sseEndpoint("/sse")
            .messageEndpoint("/mcp/message")
            .keepAliveInterval(Duration.ofSeconds(30))
            .build();
    }

    /**
     * Exposes the MCP SSE transport endpoints as a RouterFunction.
     *
     * This bean exposes:
     * - GET /sse - SSE connection endpoint (returns session ID and message endpoint)
     * - POST /mcp/message - Message endpoint for MCP JSON-RPC requests
     */
    @Bean
    public RouterFunction<ServerResponse> mcpRouterFunction(WebMvcSseServerTransportProvider transport) {
        log.info("Exposing MCP SSE endpoints via RouterFunction");
        RouterFunction<ServerResponse> routerFunction = transport.getRouterFunction();
        log.info("MCP SSE endpoints registered: GET /sse, POST /mcp/message");
        return routerFunction;
    }
}
