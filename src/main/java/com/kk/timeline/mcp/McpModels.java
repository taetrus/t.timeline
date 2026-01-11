package com.kk.timeline.mcp;

import com.fasterxml.jackson.databind.JsonNode;

import java.util.List;

record McpRequest(String jsonrpc, Object id, String method, JsonNode params) {
}

record McpResponse(String jsonrpc, Object id, JsonNode result, McpError error) {

    static McpResponse result(Object id, JsonNode result) {
        return new McpResponse("2.0", id, result, null);
    }

    static McpResponse error(Object id, McpError error) {
        return new McpResponse("2.0", id, null, error);
    }
}

record McpError(int code, String message, JsonNode data) {

    static McpError invalidRequest(String message) {
        return new McpError(-32600, message, null);
    }

    static McpError methodNotFound(String method) {
        return new McpError(-32601, "Method not found: " + method, null);
    }

    static McpError invalidParams(String message) {
        return new McpError(-32602, message, null);
    }

    static McpError internalError(String message) {
        return new McpError(-32603, message, null);
    }
}

record McpToolDefinition(String name, String description, JsonNode inputSchema) {
}

record McpToolListResult(List<McpToolDefinition> tools) {
}

record McpToolCallParams(String name, JsonNode arguments) {
}

record McpToolCallResult(List<McpContent> content) {

    static McpToolCallResult fromText(String text) {
        return new McpToolCallResult(List.of(new McpContent("text", text)));
    }
}

record McpContent(String type, String text) {
}

record McpInitializeResult(String protocolVersion, McpServerInfo serverInfo, McpCapabilities capabilities) {
}

record McpServerInfo(String name, String version) {
}

record McpCapabilities(McpToolCapabilities tools, McpPromptCapabilities prompts) {
}

record McpToolCapabilities(boolean listChanged) {
}

record McpPromptCapabilities(boolean listChanged) {
}

record McpPromptDefinition(String id, String name, String description) {
}

record McpPromptListResult(List<McpPromptDefinition> prompts) {
}

record McpPromptGetParams(String id) {
}

record McpPromptResult(List<McpPromptMessage> messages) {
}

record McpPromptMessage(String role, String content) {
}
