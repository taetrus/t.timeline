package com.kk.timeline.mcp;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;

import java.lang.reflect.ParameterizedType;
import java.lang.reflect.Type;
import java.time.Instant;
import java.util.List;

final class McpSchemas {

    private McpSchemas() {
    }

    static ObjectNode inputSchema(ObjectMapper mapper, List<McpToolRegistry.ToolParameter> parameters) {
        ObjectNode schema = mapper.createObjectNode();
        schema.put("type", "object");

        ObjectNode properties = mapper.createObjectNode();
        ArrayNode required = mapper.createArrayNode();

        for (McpToolRegistry.ToolParameter parameter : parameters) {
            ObjectNode propSchema = schemaFor(mapper, parameter.type());
            if (parameter.description() != null && !parameter.description().isBlank()) {
                propSchema.put("description", parameter.description());
            }
            properties.set(parameter.name(), propSchema);
            if (parameter.required()) {
                required.add(parameter.name());
            }
        }

        schema.set("properties", properties);
        if (!required.isEmpty()) {
            schema.set("required", required);
        }
        return schema;
    }

    private static ObjectNode schemaFor(ObjectMapper mapper, Type type) {
        ObjectNode schema = mapper.createObjectNode();

        if (type instanceof ParameterizedType parameterizedType
            && parameterizedType.getRawType() instanceof Class<?> raw
            && List.class.isAssignableFrom(raw)) {
            schema.put("type", "array");
            Type itemType = parameterizedType.getActualTypeArguments().length > 0
                ? parameterizedType.getActualTypeArguments()[0]
                : Object.class;
            schema.set("items", schemaFor(mapper, itemType));
            return schema;
        }

        Class<?> rawType = type instanceof Class<?> klass
            ? klass
            : type instanceof ParameterizedType parameterizedType
                && parameterizedType.getRawType() instanceof Class<?> raw
                ? raw
                : Object.class;

        if (rawType == String.class) {
            schema.put("type", "string");
        } else if (rawType == Integer.class || rawType == Long.class || rawType == Short.class
            || rawType == int.class || rawType == long.class || rawType == short.class) {
            schema.put("type", "integer");
        } else if (rawType == Double.class || rawType == Float.class
            || rawType == double.class || rawType == float.class) {
            schema.put("type", "number");
        } else if (rawType == Boolean.class || rawType == boolean.class) {
            schema.put("type", "boolean");
        } else if (rawType == Instant.class) {
            schema.put("type", "string");
            schema.put("format", "date-time");
        } else {
            schema.put("type", "object");
        }

        return schema;
    }
}
