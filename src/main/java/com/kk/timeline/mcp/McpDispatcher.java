package com.kk.timeline.mcp;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * Legacy MCP Dispatcher for handling JSON-RPC requests.
 *
 * This component is DISABLED by default when Spring AI MCP Server is enabled.
 *
 * @deprecated Use Spring AI MCP Server Boot Starter instead.
 */
@Component
@RequiredArgsConstructor
@Slf4j
@ConditionalOnProperty(name = "app.mcp.legacy.enabled", havingValue = "true", matchIfMissing = false)
@Deprecated(since = "1.0.0", forRemoval = true)
public class McpDispatcher {

    private static final String JSONRPC_VERSION = "2.0";
    private static final String MCP_PROTOCOL_VERSION = "2024-11-05";

    private final ObjectMapper objectMapper;
    private final McpToolRegistry toolRegistry;
    private final McpPromptProvider promptProvider;

    public McpResponse handle(McpRequest request) {
        if (request == null || request.method() == null || request.jsonrpc() == null) {
            return McpResponse.error(null, McpError.invalidRequest("Missing jsonrpc or method"));
        }
        if (!JSONRPC_VERSION.equals(request.jsonrpc())) {
            return McpResponse.error(request.id(), McpError.invalidRequest("Unsupported jsonrpc version"));
        }

        try {
            if (log.isTraceEnabled()) {
                log.trace("MCP dispatch: id={}, method={}", request.id(), request.method());
            }
            return switch (request.method()) {
                case "initialize" -> handleInitialize(request);
                case "tools/list" -> handleToolsList(request);
                case "tools/call" -> handleToolsCall(request);
                case "prompts/list" -> handlePromptsList(request);
                case "prompts/get" -> handlePromptsGet(request);
                default -> McpResponse.error(request.id(), McpError.methodNotFound(request.method()));
            };
        } catch (IllegalArgumentException e) {
            return McpResponse.error(request.id(), McpError.invalidParams(e.getMessage()));
        } catch (Exception e) {
            return McpResponse.error(request.id(), McpError.internalError(e.getMessage()));
        }
    }

    private McpResponse handleInitialize(McpRequest request) {
        log.trace("MCP initialize requested");
        McpInitializeResult result = new McpInitializeResult(
            MCP_PROTOCOL_VERSION,
            new McpServerInfo("timeline-mcp", "0.0.1"),
            new McpCapabilities(new McpToolCapabilities(false), new McpPromptCapabilities(false))
        );
        return McpResponse.result(request.id(), objectMapper.valueToTree(result));
    }

    private McpResponse handleToolsList(McpRequest request) {
        McpToolListResult result = new McpToolListResult(toolRegistry.listTools());
        log.trace("MCP tools/list returned {} tools", result.tools().size());
        return McpResponse.result(request.id(), objectMapper.valueToTree(result));
    }

    private McpResponse handleToolsCall(McpRequest request) {
        McpToolCallParams params = readParams(request, McpToolCallParams.class);
        if (log.isTraceEnabled()) {
            log.trace("MCP tools/call requested: {}", params.name());
        }
        McpToolCallResult result = toolRegistry.callTool(params.name(), params.arguments());
        return McpResponse.result(request.id(), objectMapper.valueToTree(result));
    }

    private McpResponse handlePromptsList(McpRequest request) {
        McpPromptListResult result = new McpPromptListResult(promptProvider.listPrompts());
        log.trace("MCP prompts/list returned {} prompts", result.prompts().size());
        return McpResponse.result(request.id(), objectMapper.valueToTree(result));
    }

    private McpResponse handlePromptsGet(McpRequest request) {
        McpPromptGetParams params = readParams(request, McpPromptGetParams.class);
        log.trace("MCP prompts/get requested: {}", params.id());
        McpPromptResult result = promptProvider.getPrompt(params.id());
        if (result == null) {
            return McpResponse.error(request.id(), McpError.invalidParams("Unknown prompt id: " + params.id()));
        }
        return McpResponse.result(request.id(), objectMapper.valueToTree(result));
    }

    private <T> T readParams(McpRequest request, Class<T> type) {
        JsonNode params = request.params();
        if (params == null || params.isNull()) {
            throw new IllegalArgumentException("Missing params for " + request.method());
        }
        return objectMapper.convertValue(params, type);
    }
}
