package com.kk.timeline.mcp;

import io.modelcontextprotocol.server.McpServerFeatures.SyncPromptSpecification;
import io.modelcontextprotocol.spec.McpSchema.GetPromptResult;
import io.modelcontextprotocol.spec.McpSchema.Prompt;
import io.modelcontextprotocol.spec.McpSchema.PromptArgument;
import io.modelcontextprotocol.spec.McpSchema.PromptMessage;
import io.modelcontextprotocol.spec.McpSchema.Role;
import io.modelcontextprotocol.spec.McpSchema.TextContent;
import jakarta.annotation.PostConstruct;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.Resource;
import org.springframework.util.StreamUtils;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

/**
 * MCP Prompts for Timeline.
 *
 * Returns a single List bean so the Spring AI MCP autoconfigure can discover them
 * (it injects ObjectProvider<List<SyncPromptSpecification>>).
 */
@Configuration
@Slf4j
public class TimelineMcpPrompts {

    @Value("${app.ai.system-prompt-path:classpath:prompts/system-prompt-openrouter.txt}")
    private Resource systemPromptResource;

    private String systemPromptText;

    @PostConstruct
    public void init() {
        try {
            systemPromptText = StreamUtils.copyToString(
                systemPromptResource.getInputStream(), StandardCharsets.UTF_8);
            log.info("MCP Prompts: loaded system prompt from {}", systemPromptResource.getDescription());
        } catch (Exception e) {
            systemPromptText = "You are an AI assistant for a Timeline Visualization system tracking EMs, SMs, and CMs.";
            log.warn("MCP Prompts: failed to load system prompt, using default: {}", e.getMessage());
        }
    }

    @Bean
    public List<SyncPromptSpecification> timelinePrompts() {
        return List.of(
            prompt("timeline-system-prompt",
                "System prompt for the Timeline AI assistant",
                List.of(),
                args -> new GetPromptResult("Timeline System Prompt",
                    List.of(new PromptMessage(Role.ASSISTANT, new TextContent(systemPromptText))))),

            prompt("analyze-em",
                "Analyze a specific EM and its child SMs and CMs",
                List.of(arg("emName", "EM name (e.g., EM1, E1)", true)),
                args -> {
                    String emName = arg(args, "emName", "EM1");
                    return new GetPromptResult("Analyze EM: " + emName, List.of(new PromptMessage(Role.USER, new TextContent("""
                        Please analyze the EM named '%s' in detail:
                        1. Use getEMByName to get the EM details
                        2. Use getSMsForEMByName to get all SMs
                        3. For each SM, use getCMsForSMByName to get CMs
                        4. Summarize: time range, SM distribution, CMs per SM, any CMs extending beyond SMs
                        """.formatted(emName)))));
                }),

            prompt("find-time-gaps",
                "Find gaps in SM coverage for an EM",
                List.of(arg("emName", "EM name to analyze", true)),
                args -> {
                    String emName = arg(args, "emName", "EM1");
                    return new GetPromptResult("Find Time Gaps: " + emName, List.of(new PromptMessage(Role.USER, new TextContent("""
                        Analyze EM '%s' for time gaps:
                        1. Get SMs using getSMsForEMByName
                        2. Check contiguity (each SM should start where the previous ends)
                        3. Check CMs for gaps within each SM
                        4. Report gaps with time ranges and suggest fixes
                        """.formatted(emName)))));
                }),

            prompt("create-timeline",
                "Create a new EM with SMs and CMs",
                List.of(arg("emName", "Name for the new EM", true),
                        arg("startTime", "Start time (ISO-8601)", true),
                        arg("smCount", "Number of SMs", true),
                        arg("smDuration", "Duration per SM in minutes", true)),
                args -> {
                    String emName = arg(args, "emName", "NewEM");
                    String startTime = arg(args, "startTime", "2024-01-01T10:00:00Z");
                    String smCount = arg(args, "smCount", "3");
                    String smDuration = arg(args, "smDuration", "10");
                    return new GetPromptResult("Create Timeline: " + emName, List.of(new PromptMessage(Role.USER, new TextContent("""
                        Create a timeline: EM '%s' starting at %s with %s SMs of %s min each.
                        1. createEM with name and start time
                        2. Create %s contiguous SMs (SM1, SM2, ...)
                        3. Add one CM per SM covering 80%% of its duration
                        4. Report the structure
                        """.formatted(emName, startTime, smCount, smDuration, smCount)))));
                }),

            prompt("compare-ems",
                "Compare two EMs",
                List.of(arg("emName1", "First EM name", true),
                        arg("emName2", "Second EM name", true)),
                args -> {
                    String em1 = arg(args, "emName1", "EM1");
                    String em2 = arg(args, "emName2", "EM2");
                    return new GetPromptResult("Compare: " + em1 + " vs " + em2, List.of(new PromptMessage(Role.USER, new TextContent("""
                        Compare EMs '%s' and '%s':
                        1. Get both EMs and their SMs/CMs
                        2. Compare: total duration, SM count, avg SM duration, CMs per SM, boundary extensions
                        3. Summarize similarities and differences
                        """.formatted(em1, em2)))));
                }),

            prompt("timeline-summary",
                "Comprehensive summary of the entire timeline system",
                List.of(),
                args -> new GetPromptResult("Timeline Summary", List.of(new PromptMessage(Role.USER, new TextContent("""
                    Summarize the entire timeline system:
                    1. Use count tools for totals
                    2. List all EMs and their structures
                    3. Report: total time range, avg SMs/EM, avg CMs/SM, anomalies
                    """))))),

            prompt("active-at-time",
                "Find all elements active at a specific timestamp",
                List.of(arg("timestamp", "Time in ISO-8601 or HH:MM format", true)),
                args -> {
                    String ts = arg(args, "timestamp", "10:30");
                    return new GetPromptResult("Active at: " + ts, List.of(new PromptMessage(Role.USER, new TextContent("""
                        Find all active elements at '%s':
                        1. Check each EM's time range
                        2. Use getActiveSMsAt for matching EMs
                        3. Use getActiveCMsAt for matching SMs
                        4. Show the hierarchy of active elements
                        """.formatted(ts)))));
                }),

            prompt("configure-visualization",
                "Configure timeline display (colors, zoom, filters)",
                List.of(arg("action", "Action: filter, highlight, zoom, colors, or reset", true),
                        arg("target", "Target elements or values", false)),
                args -> {
                    String action = arg(args, "action", "reset");
                    String target = arg(args, "target", "");
                    return new GetPromptResult("Configure: " + action, List.of(new PromptMessage(Role.USER, new TextContent("""
                        Configure visualization - Action: %s, Target: %s
                        Tools: configureTimelineDisplay, filterTimelineByEntities, filterTimelineByTimeRange,
                        highlightTimelineElements, zoomTimeline, resetTimelineConfig
                        """.formatted(action, target)))));
                })
        );
    }

    // Helper to create a prompt spec with less boilerplate
    private SyncPromptSpecification prompt(String name, String description,
            List<PromptArgument> arguments,
            java.util.function.Function<Map<String, Object>, GetPromptResult> handler) {
        return new SyncPromptSpecification(
            new Prompt(name, description, arguments),
            (exchange, request) -> handler.apply(request.arguments())
        );
    }

    private static PromptArgument arg(String name, String description, boolean required) {
        return new PromptArgument(name, description, required);
    }

    private static String arg(Map<String, Object> args, String key, String defaultValue) {
        if (args == null || !args.containsKey(key)) return defaultValue;
        Object value = args.get(key);
        return value != null ? value.toString() : defaultValue;
    }
}
