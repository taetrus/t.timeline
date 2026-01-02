package com.kk.timeline.ai;

import lombok.RequiredArgsConstructor;
import org.springframework.ai.tool.ToolCallbackProvider;
import org.springframework.ai.tool.method.MethodToolCallbackProvider;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
@RequiredArgsConstructor
public class ToolCallbackConfig {

    private final TimelineTools timelineTools;
    private final TimelineConfigTools timelineConfigTools;

    @Bean
    public ToolCallbackProvider timelineToolCallbackProvider() {
        return MethodToolCallbackProvider.builder()
            .toolObjects(timelineTools, timelineConfigTools)
            .build();
    }
}
