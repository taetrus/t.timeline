package com.kk.timeline.mcp;

import com.kk.timeline.ai.TimelineConfigTools;
import com.kk.timeline.ai.TimelineTools;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.ai.tool.ToolCallbackProvider;
import org.springframework.ai.tool.method.MethodToolCallbackProvider;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;

/**
 * Spring AI MCP Server Configuration.
 *
 * Registers all timeline tools with the MCP server. The Spring AI MCP Server
 * Boot Starter auto-configures the SSE transport (GET /sse, POST /mcp/message)
 * and discovers this ToolCallbackProvider, SyncResourceSpecification beans
 * (TimelineMcpResources), and SyncPromptSpecification beans (TimelineMcpPrompts).
 */
@Configuration
@RequiredArgsConstructor
@Slf4j
public class McpServerConfiguration {

    private final TimelineTools timelineTools;
    private final TimelineConfigTools timelineConfigTools;

    /**
     * Primary ToolCallbackProvider that exposes all timeline @Tool methods to
     * both the MCP server and the AI ChatClient.
     */
    @Bean
    @Primary
    public ToolCallbackProvider timelineToolCallbackProvider() {
        ToolCallbackProvider provider = MethodToolCallbackProvider.builder()
            .toolObjects(timelineTools, timelineConfigTools)
            .build();

        ToolCallback[] callbacks = provider.getToolCallbacks();
        log.info("Registered {} tools with MCP server", callbacks.length);
        for (ToolCallback callback : callbacks) {
            log.debug("  - {}: {}", callback.getToolDefinition().name(),
                callback.getToolDefinition().description());
        }

        return provider;
    }
}
