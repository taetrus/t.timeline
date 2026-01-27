package com.kk.timeline.mcp;

import jakarta.annotation.PostConstruct;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Component;
import org.springframework.util.StreamUtils;

import java.nio.charset.StandardCharsets;
import java.util.List;

/**
 * Legacy MCP Prompt Provider.
 *
 * This component is DISABLED by default when Spring AI MCP Server is enabled.
 * Use TimelineMcpPrompts for the new Spring AI MCP compatible prompts.
 *
 * @deprecated Use TimelineMcpPrompts instead.
 */
@Component
@Slf4j
@ConditionalOnProperty(name = "app.mcp.legacy.enabled", havingValue = "true", matchIfMissing = false)
@Deprecated(since = "1.0.0", forRemoval = true)
public class McpPromptProvider {

    private static final String PROMPT_ID = "timeline-system-prompt";

    @Value("${app.ai.system-prompt-path:classpath:prompts/system-prompt-openrouter.txt}")
    private Resource systemPromptResource;

    private String systemPrompt;

    @PostConstruct
    public void init() {
        try {
            systemPrompt = StreamUtils.copyToString(systemPromptResource.getInputStream(), StandardCharsets.UTF_8);
            log.trace("MCP prompt loaded from {}", systemPromptResource.getDescription());
        } catch (Exception e) {
            systemPrompt = "You are an AI assistant for a timeline visualization system.";
            log.trace("MCP prompt load failed, using fallback: {}", e.getMessage());
        }
    }

    public List<McpPromptDefinition> listPrompts() {
        log.trace("MCP prompts/list requested");
        return List.of(new McpPromptDefinition(
            PROMPT_ID,
            "Timeline System Prompt",
            "System instructions used by the timeline AI tools"
        ));
    }

    public McpPromptResult getPrompt(String id) {
        log.trace("MCP prompts/get requested: {}", id);
        if (!PROMPT_ID.equals(id)) {
            return null;
        }
        return new McpPromptResult(List.of(new McpPromptMessage("system", systemPrompt)));
    }
}
