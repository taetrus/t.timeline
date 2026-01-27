package com.kk.timeline.mcp;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.JavaType;
import com.kk.timeline.ai.TimelineConfigTools;
import com.kk.timeline.ai.TimelineTools;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.DefaultParameterNameDiscoverer;
import org.springframework.core.ParameterNameDiscoverer;
import org.springframework.stereotype.Component;

import java.lang.reflect.Method;
import java.lang.reflect.Parameter;
import java.lang.reflect.Type;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Legacy MCP Tool Registry that uses reflection to discover @Tool methods.
 *
 * This component is DISABLED by default when Spring AI MCP Server is enabled.
 * The Spring AI MCP Server Boot Starter handles tool discovery automatically.
 *
 * @deprecated Use Spring AI MCP Server Boot Starter instead.
 */
@Component
@Slf4j
@ConditionalOnProperty(name = "app.mcp.legacy.enabled", havingValue = "true", matchIfMissing = false)
@Deprecated(since = "1.0.0", forRemoval = true)
public class McpToolRegistry {

    private final ObjectMapper objectMapper;
    private final ParameterNameDiscoverer nameDiscoverer = new DefaultParameterNameDiscoverer();
    private final Map<String, ToolMethod> tools = new LinkedHashMap<>();

    public McpToolRegistry(ObjectMapper objectMapper, TimelineTools timelineTools, TimelineConfigTools timelineConfigTools) {
        this.objectMapper = objectMapper;
        registerTools(List.of(timelineTools, timelineConfigTools));
    }

    private void registerTools(List<Object> toolObjects) {
        for (Object toolObject : toolObjects) {
            for (Method method : toolObject.getClass().getMethods()) {
                Tool tool = method.getAnnotation(Tool.class);
                if (tool == null) {
                    continue;
                }
                String toolName = tool.name().isBlank() ? method.getName() : tool.name();
                if (tools.containsKey(toolName)) {
                    throw new IllegalStateException("Duplicate tool name: " + toolName);
                }
                tools.put(toolName, ToolMethod.from(toolObject, method, toolName, tool.description(), nameDiscoverer));
            }
        }
    }

    public List<McpToolDefinition> listTools() {
        List<McpToolDefinition> definitions = new ArrayList<>();
        for (ToolMethod toolMethod : tools.values()) {
            JsonNode schema = McpSchemas.inputSchema(objectMapper, toolMethod.parameters());
            definitions.add(new McpToolDefinition(toolMethod.name(), toolMethod.description(), schema));
        }
        log.trace("MCP tools/list built {} definitions", definitions.size());
        return definitions;
    }

    public McpToolCallResult callTool(String name, JsonNode arguments) {
        ToolMethod tool = tools.get(name);
        if (tool == null) {
            throw new IllegalArgumentException("Unknown tool: " + name);
        }
        if (log.isTraceEnabled()) {
            log.trace("MCP tool invocation: {} args={}", name, arguments);
        }
        Object[] args = buildArguments(tool, arguments);
        try {
            Object result = tool.method().invoke(tool.target(), args);
            String payload = objectMapper.writeValueAsString(result);
            return McpToolCallResult.fromText(payload);
        } catch (ReflectiveOperationException e) {
            throw new IllegalArgumentException("Failed to invoke tool: " + name + " (" + e.getMessage() + ")");
        } catch (Exception e) {
            throw new IllegalArgumentException("Tool execution error: " + e.getMessage());
        }
    }

    private Object[] buildArguments(ToolMethod tool, JsonNode arguments) {
        List<ToolParameter> params = tool.parameters();
        Object[] args = new Object[params.size()];
        for (int i = 0; i < params.size(); i++) {
            ToolParameter param = params.get(i);
            JsonNode valueNode = arguments != null && arguments.has(param.name())
                ? arguments.get(param.name())
                : null;
            if ((valueNode == null || valueNode.isNull()) && param.required()) {
                throw new IllegalArgumentException("Missing required parameter: " + param.name());
            }
            if (valueNode == null || valueNode.isNull()) {
                args[i] = defaultValue(param);
            } else {
                JavaType javaType = objectMapper.getTypeFactory().constructType(param.type());
                args[i] = objectMapper.convertValue(valueNode, javaType);
            }
        }
        return args;
    }

    private Object defaultValue(ToolParameter param) {
        Class<?> raw = param.rawType();
        if (!raw.isPrimitive()) {
            return null;
        }
        if (raw == boolean.class) {
            return false;
        }
        if (raw == long.class) {
            return 0L;
        }
        if (raw == int.class) {
            return 0;
        }
        if (raw == double.class) {
            return 0.0d;
        }
        if (raw == float.class) {
            return 0.0f;
        }
        if (raw == short.class) {
            return (short) 0;
        }
        if (raw == byte.class) {
            return (byte) 0;
        }
        if (raw == char.class) {
            return '\0';
        }
        return null;
    }

    record ToolMethod(String name, String description, Object target, Method method, List<ToolParameter> parameters) {
        static ToolMethod from(Object target, Method method, String name, String description, ParameterNameDiscoverer discoverer) {
            String[] paramNames = discoverer.getParameterNames(method);
            Parameter[] params = method.getParameters();
            List<ToolParameter> toolParams = new ArrayList<>();
            for (int i = 0; i < params.length; i++) {
                Parameter param = params[i];
                ToolParam toolParam = param.getAnnotation(ToolParam.class);
                String paramName = paramNames != null && i < paramNames.length ? paramNames[i] : param.getName();
                String paramDescription = toolParam != null ? toolParam.description() : "";
                boolean required = toolParam != null && toolParam.required();
                if (param.getType().isPrimitive()) {
                    required = true;
                }
                toolParams.add(new ToolParameter(
                    paramName,
                    paramDescription,
                    required,
                    param.getParameterizedType(),
                    param.getType()
                ));
            }
            return new ToolMethod(name, description, target, method, List.copyOf(toolParams));
        }
    }

    record ToolParameter(String name, String description, boolean required, Type type, Class<?> rawType) {}
}
