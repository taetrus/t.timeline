# MCP Server (In-Process)

This document describes the MCP server implemented in `src/main/java/com/kk/timeline/mcp/`, how requests flow through the package, and how to build MCP clients (including Spring AI clients) against `/mcp`.

## Overview

The MCP server is an in-process HTTP JSON-RPC endpoint hosted by the existing Spring Boot app. It exposes the same tool surface as the Spring AI `@Tool` methods, plus the system prompt as an MCP prompt.

Endpoint:
- `POST /mcp` (JSON-RPC 2.0)

Supported methods:
- `initialize`
- `tools/list`
- `tools/call`
- `prompts/list`
- `prompts/get`

## Package Contents and Responsibilities

`src/main/java/com/kk/timeline/mcp/` contains:

- `McpController`
  - HTTP entrypoint at `/mcp`.
  - Logs request id/method at TRACE.
  - Delegates all routing to `McpDispatcher`.

- `McpDispatcher`
  - JSON-RPC router for the MCP methods.
  - Builds results and JSON-RPC error responses.
  - Logs per-method TRACE events and list sizes.

- `McpToolRegistry`
  - Reflects Spring AI `@Tool` methods from:
    - `com.kk.timeline.ai.TimelineTools`
    - `com.kk.timeline.ai.TimelineConfigTools`
  - Builds JSON schema for tool input params.
  - Invokes tool methods and serializes the return value to JSON text.

- `McpSchemas`
  - Maps Java parameter types to JSON schema:
    - `String` -> `"string"`
    - `Long`/`Integer` -> `"integer"`
    - `Double`/`Float` -> `"number"`
    - `boolean` -> `"boolean"`
    - `List<T>` -> `"array"` with `items` schema
    - `Instant` -> `"string"` with `format: "date-time"`

- `McpModels`
  - JSON-RPC request/response records, tool list/call models, prompt models, and error models.
  - MCP content is returned as `type: "text"` items. The `text` value is JSON for structured results.

- `McpPromptProvider`
  - Exposes the system prompt via MCP:
    - Prompt id: `timeline-system-prompt`
  - Loads from `app.ai.system-prompt-path` with a fallback string.

## Request Flow

1. Client sends JSON-RPC request to `POST /mcp`.
2. `McpController` logs and forwards to `McpDispatcher`.
3. `McpDispatcher` routes to the method handler:
   - `tools/list` -> `McpToolRegistry.listTools()`
   - `tools/call` -> `McpToolRegistry.callTool(...)`
   - `prompts/list`/`prompts/get` -> `McpPromptProvider`
4. Errors are converted to JSON-RPC errors:
   - `-32600` invalid request
   - `-32601` method not found
   - `-32602` invalid params
   - `-32603` internal error

## Tool Schema and Parameter Names

Tool parameters are discovered via reflection and `DefaultParameterNameDiscoverer`. If compiled without `-parameters`, Java may emit generic names like `arg0`. To keep stable MCP input names, compile with:

```
-parameters
```

## Logging

TRACE logs exist across the MCP stack:

```
logging:
  level:
    com.kk.timeline.mcp: TRACE
```

## Example Usage (Raw JSON-RPC)

Initialize:

```json
{"jsonrpc":"2.0","id":1,"method":"initialize","params":{}}
```

List tools:

```json
{"jsonrpc":"2.0","id":2,"method":"tools/list","params":{}}
```

Call a tool:

```json
{"jsonrpc":"2.0","id":3,"method":"tools/call","params":{"name":"getEMByName","arguments":{"name":"E1"}}}
```

List prompts:

```json
{"jsonrpc":"2.0","id":4,"method":"prompts/list","params":{}}
```

Get prompt:

```json
{"jsonrpc":"2.0","id":5,"method":"prompts/get","params":{"id":"timeline-system-prompt"}}
```

## Example Usage (PowerShell)

```powershell
Invoke-RestMethod `
  -Method Post `
  -Uri "http://localhost:8080/mcp" `
  -ContentType "application/json" `
  -Body '{"jsonrpc":"2.0","id":3,"method":"tools/call","params":{"name":"countEMs","arguments":{}}}'
```

## Example: Java MCP Client (RestClient)

This client focuses on the MCP JSON-RPC protocol and is framework-agnostic. It uses Spring Boot `RestClient` for convenience.

```java
package com.example.mcpclient;

import com.fasterxml.jackson.databind.JsonNode;
import org.springframework.http.MediaType;
import org.springframework.web.client.RestClient;

import java.util.List;
import java.util.Map;

public class McpClient {

    private final RestClient restClient;

    public McpClient(String baseUrl) {
        this.restClient = RestClient.builder()
            .baseUrl(baseUrl)
            .build();
    }

    public McpResponse initialize() {
        return callRpc(new McpRequest("2.0", 1, "initialize", Map.of()));
    }

    public McpToolListResult listTools() {
        McpResponse response = callRpc(new McpRequest("2.0", 2, "tools/list", Map.of()));
        return Jsons.toValue(response.result(), McpToolListResult.class);
    }

    public McpPromptListResult listPrompts() {
        McpResponse response = callRpc(new McpRequest("2.0", 3, "prompts/list", Map.of()));
        return Jsons.toValue(response.result(), McpPromptListResult.class);
    }

    public McpPromptResult getPrompt(String id) {
        McpResponse response = callRpc(new McpRequest("2.0", 4, "prompts/get", Map.of("id", id)));
        return Jsons.toValue(response.result(), McpPromptResult.class);
    }

    public McpToolCallResult callTool(String name, Map<String, Object> arguments) {
        McpResponse response = callRpc(new McpRequest(
            "2.0",
            5,
            "tools/call",
            Map.of("name", name, "arguments", arguments)
        ));
        return Jsons.toValue(response.result(), McpToolCallResult.class);
    }

    private McpResponse callRpc(McpRequest request) {
        return restClient.post()
            .uri("/mcp")
            .contentType(MediaType.APPLICATION_JSON)
            .body(request)
            .retrieve()
            .body(McpResponse.class);
    }

    public record McpRequest(String jsonrpc, Object id, String method, Object params) {}

    public record McpResponse(String jsonrpc, Object id, JsonNode result, McpError error) {}

    public record McpError(int code, String message, JsonNode data) {}

    public record McpToolListResult(List<McpToolDefinition> tools) {}

    public record McpToolDefinition(String name, String description, JsonNode inputSchema) {}

    public record McpToolCallResult(List<McpContent> content) {}

    public record McpContent(String type, String text) {}

    public record McpPromptListResult(List<McpPromptDefinition> prompts) {}

    public record McpPromptDefinition(String id, String name, String description) {}

    public record McpPromptResult(List<McpPromptMessage> messages) {}

    public record McpPromptMessage(String role, String content) {}
}

final class Jsons {
    private static final com.fasterxml.jackson.databind.ObjectMapper MAPPER =
        new com.fasterxml.jackson.databind.ObjectMapper();

    static <T> T toValue(com.fasterxml.jackson.databind.JsonNode node, Class<T> type) {
        return MAPPER.convertValue(node, type);
    }
}
```

### Parsing Tool Output

Tool results are returned as `text` content. For structured results, `text` is JSON.

```java
McpToolCallResult result = client.callTool("getEMByName", Map.of("name", "E1"));
String payload = result.content().get(0).text(); // JSON string
AIResponseDTO.EMDTO em = new ObjectMapper().readValue(payload, AIResponseDTO.EMDTO.class);
```

## Example: Spring AI Client Using MCP Proxy Tools

This example uses Spring AI tool-calling, but proxies tool execution to the MCP server. The idea is:

1. Define `@Tool` methods that call MCP.
2. Register them with `MethodToolCallbackProvider`.
3. Let Spring AI call the tools as usual.

### MCP Proxy Tools

```java
package com.example.mcpclient;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.kk.timeline.ai.AIResponseDTO;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.stereotype.Component;

import java.util.Map;

@Component
public class McpProxyTools {

    private final McpClient mcpClient;
    private final ObjectMapper objectMapper;

    public McpProxyTools(McpClient mcpClient, ObjectMapper objectMapper) {
        this.mcpClient = mcpClient;
        this.objectMapper = objectMapper;
    }

    @Tool(name = "countEMs", description = "Proxy to MCP countEMs")
    public long countEMs() throws Exception {
        String payload = mcpClient.callTool("countEMs", Map.of()).content().get(0).text();
        return objectMapper.readValue(payload, Long.class);
    }

    @Tool(name = "getEMByName", description = "Proxy to MCP getEMByName")
    public AIResponseDTO.EMDTO getEMByName(
        @ToolParam(required = true, description = "EM name like E1") String name
    ) throws Exception {
        String payload = mcpClient.callTool("getEMByName", Map.of("name", name)).content().get(0).text();
        return objectMapper.readValue(payload, AIResponseDTO.EMDTO.class);
    }
}
```

### Tool Registration

```java
package com.example.mcpclient;

import org.springframework.ai.tool.ToolCallbackProvider;
import org.springframework.ai.tool.method.MethodToolCallbackProvider;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class McpToolCallbackConfig {

    @Bean
    public ToolCallbackProvider mcpToolCallbackProvider(McpProxyTools mcpProxyTools) {
        return MethodToolCallbackProvider.builder()
            .toolObjects(mcpProxyTools)
            .build();
    }
}
```

### Spring AI Agent Example

```java
package com.example.mcpclient;

import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.openai.OpenAiChatOptions;
import org.springframework.ai.tool.ToolCallbackProvider;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class TimelineAgent {

    private final ChatModel chatModel;
    private final ToolCallbackProvider toolCallbackProvider;

    public TimelineAgent(ChatModel chatModel, ToolCallbackProvider toolCallbackProvider) {
        this.chatModel = chatModel;
        this.toolCallbackProvider = toolCallbackProvider;
    }

    public String ask(String message) {
        OpenAiChatOptions options = OpenAiChatOptions.builder()
            .toolCallbacks(toolCallbackProvider.getToolCallbacks())
            .build();

        Prompt prompt = new Prompt(List.of(new UserMessage(message)), options);
        ChatResponse response = chatModel.call(prompt);
        return response.getResult().getOutput().getText();
    }
}
```

### Putting It Together

```java
McpClient mcpClient = new McpClient("http://localhost:8080");
String response = timelineAgent.ask("Show me E1 and its time bounds.");
```

## Notes and Constraints

- The MCP server is stateless. Conversation state should be tracked client-side.
- The server returns tool output as JSON string content; clients must parse it.
- Tools can mutate data (create/update/delete). Add auth or a read-only gate before exposing `/mcp` publicly.
