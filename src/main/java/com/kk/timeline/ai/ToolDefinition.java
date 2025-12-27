package com.kk.timeline.ai;

import java.util.function.Function;

public record ToolDefinition(
    String name,
    String description,
    Function<Object, Object> function,
    Class<?> inputType
) {
}
