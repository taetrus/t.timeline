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
 * Spring AI MCP Prompts for Timeline.
 * Provides system prompts and specialized prompts for timeline operations.
 *
 * These beans are automatically discovered by Spring AI MCP Server Boot Starter
 * and registered with the MCP server.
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
                systemPromptResource.getInputStream(),
                StandardCharsets.UTF_8
            );
            log.info("MCP Prompts: loaded system prompt from {}", systemPromptResource.getDescription());
        } catch (Exception e) {
            systemPromptText = getDefaultSystemPrompt();
            log.warn("MCP Prompts: failed to load system prompt, using default: {}", e.getMessage());
        }
    }

    /**
     * System prompt for timeline AI assistant
     */
    @Bean
    public SyncPromptSpecification timelineSystemPrompt() {
        return new SyncPromptSpecification(
            new Prompt("timeline-system-prompt", "System prompt for the Timeline AI assistant with full context about the data model and available tools", List.of()),
            (exchange, request) -> {
                log.info("MCP Prompt: timeline-system-prompt requested");
                return new GetPromptResult(
                    "Timeline System Prompt",
                    List.of(new PromptMessage(Role.ASSISTANT, new TextContent(systemPromptText)))
                );
            }
        );
    }

    /**
     * Prompt for analyzing a specific EM
     */
    @Bean
    public SyncPromptSpecification analyzeEmPrompt() {
        return new SyncPromptSpecification(
            new Prompt("analyze-em", "Analyze a specific EM (Execution Module) and its child SMs and CMs", List.of(
                new PromptArgument("emName", "The name of the EM to analyze (e.g., EM1, E1)", true)
            )),
            (exchange, request) -> {
                String emName = getArgument(request.arguments(), "emName", "EM1");
                log.info("MCP Prompt: analyze-em requested for {}", emName);
                String prompt = """
                    Please analyze the EM named '%s' in detail:

                    1. First, use getEMByName to get the EM details
                    2. Then use getSMsForEMByName to get all SMs for this EM
                    3. For each SM, use getCMsForSMByName to get its CMs
                    4. Provide a summary including:
                       - EM time range and duration
                       - Number of SMs and their time distribution
                       - Number of CMs per SM
                       - Any CMs that extend beyond their parent SM
                       - Overall timeline coverage
                    """.formatted(emName);
                return new GetPromptResult(
                    "Analyze EM: " + emName,
                    List.of(new PromptMessage(Role.USER, new TextContent(prompt)))
                );
            }
        );
    }

    /**
     * Prompt for finding time gaps in the timeline
     */
    @Bean
    public SyncPromptSpecification findTimeGapsPrompt() {
        return new SyncPromptSpecification(
            new Prompt("find-time-gaps", "Find gaps in the timeline where no SMs or CMs are active", List.of(
                new PromptArgument("emName", "The name of the EM to analyze for gaps (e.g., EM1)", true)
            )),
            (exchange, request) -> {
                String emName = getArgument(request.arguments(), "emName", "EM1");
                log.info("MCP Prompt: find-time-gaps requested for {}", emName);
                String prompt = """
                    Analyze the timeline for EM '%s' to find any time gaps:

                    1. Get the EM and all its SMs using getSMsForEMByName
                    2. Check if SMs are contiguous (each SM should start exactly when the previous one ends)
                    3. For each SM, check its CMs for gaps
                    4. Report any gaps found with their time ranges
                    5. Suggest how to fill the gaps if any are found
                    """.formatted(emName);
                return new GetPromptResult(
                    "Find Time Gaps in: " + emName,
                    List.of(new PromptMessage(Role.USER, new TextContent(prompt)))
                );
            }
        );
    }

    /**
     * Prompt for creating a new timeline structure
     */
    @Bean
    public SyncPromptSpecification createTimelinePrompt() {
        return new SyncPromptSpecification(
            new Prompt("create-timeline", "Create a new EM with a structured set of SMs and CMs", List.of(
                new PromptArgument("emName", "Name for the new EM", true),
                new PromptArgument("startTime", "Start time in ISO-8601 format (e.g., 2024-01-01T10:00:00Z)", true),
                new PromptArgument("smCount", "Number of SMs to create", true),
                new PromptArgument("smDuration", "Duration of each SM in minutes", true)
            )),
            (exchange, request) -> {
                String emName = getArgument(request.arguments(), "emName", "NewEM");
                String startTime = getArgument(request.arguments(), "startTime", "2024-01-01T10:00:00Z");
                String smCount = getArgument(request.arguments(), "smCount", "3");
                String smDuration = getArgument(request.arguments(), "smDuration", "10");
                log.info("MCP Prompt: create-timeline requested - em={}, start={}, sms={}, duration={}",
                    emName, startTime, smCount, smDuration);
                String prompt = """
                    Create a new timeline structure with the following specifications:

                    - EM Name: %s
                    - Start Time: %s
                    - Number of SMs: %s
                    - Duration per SM: %s minutes

                    Steps:
                    1. Create the EM using createEM with the specified name and start time
                    2. Create %s contiguous SMs, each lasting %s minutes
                    3. Name the SMs as SM1, SM2, etc.
                    4. For each SM, create at least one CM that covers 80%% of the SM duration
                    5. Report the created structure with all IDs and time ranges
                    """.formatted(emName, startTime, smCount, smDuration, smCount, smDuration);
                return new GetPromptResult(
                    "Create Timeline: " + emName,
                    List.of(new PromptMessage(Role.USER, new TextContent(prompt)))
                );
            }
        );
    }

    /**
     * Prompt for comparing two EMs
     */
    @Bean
    public SyncPromptSpecification compareEmsPrompt() {
        return new SyncPromptSpecification(
            new Prompt("compare-ems", "Compare two EMs to find similarities and differences", List.of(
                new PromptArgument("emName1", "Name of the first EM", true),
                new PromptArgument("emName2", "Name of the second EM", true)
            )),
            (exchange, request) -> {
                String emName1 = getArgument(request.arguments(), "emName1", "EM1");
                String emName2 = getArgument(request.arguments(), "emName2", "EM2");
                log.info("MCP Prompt: compare-ems requested for {} and {}", emName1, emName2);
                String prompt = """
                    Compare the two EMs '%s' and '%s':

                    1. Get details for both EMs using getEMByName
                    2. Get SMs for both using getSMsForEMByName
                    3. Get CMs for each SM
                    4. Compare:
                       - Total duration of each EM
                       - Number of SMs in each
                       - Average SM duration
                       - Number of CMs per SM
                       - Whether CMs extend beyond SM boundaries
                    5. Provide a summary of similarities and differences
                    """.formatted(emName1, emName2);
                return new GetPromptResult(
                    "Compare EMs: " + emName1 + " vs " + emName2,
                    List.of(new PromptMessage(Role.USER, new TextContent(prompt)))
                );
            }
        );
    }

    /**
     * Prompt for timeline summary
     */
    @Bean
    public SyncPromptSpecification timelineSummaryPrompt() {
        return new SyncPromptSpecification(
            new Prompt("timeline-summary", "Get a comprehensive summary of the entire timeline system", List.of()),
            (exchange, request) -> {
                log.info("MCP Prompt: timeline-summary requested");
                String prompt = """
                    Provide a comprehensive summary of the entire timeline system:

                    1. Use countEMs, countSMs, countCMs to get totals
                    2. Use getAllEMs to list all EMs
                    3. For each EM, analyze its structure
                    4. Provide:
                       - Total counts of each entity type
                       - Time range covered by the entire system
                       - Average number of SMs per EM
                       - Average number of CMs per SM
                       - Any anomalies (CMs extending beyond SMs, gaps, etc.)
                    """;
                return new GetPromptResult(
                    "Timeline System Summary",
                    List.of(new PromptMessage(Role.USER, new TextContent(prompt)))
                );
            }
        );
    }

    /**
     * Prompt for querying active elements at a specific time
     */
    @Bean
    public SyncPromptSpecification activeAtTimePrompt() {
        return new SyncPromptSpecification(
            new Prompt("active-at-time", "Find all elements active at a specific timestamp", List.of(
                new PromptArgument("timestamp", "Time to query in ISO-8601 format or HH:MM format", true)
            )),
            (exchange, request) -> {
                String timestamp = getArgument(request.arguments(), "timestamp", "10:30");
                log.info("MCP Prompt: active-at-time requested for {}", timestamp);
                String prompt = """
                    Find all timeline elements active at time '%s':

                    1. For each EM, check if the timestamp falls within its range
                    2. Use getActiveSMsAt for each matching EM
                    3. Use getActiveCMsAt for each matching SM
                    4. Report all active EMs, SMs, and CMs at that time
                    5. Show the hierarchy of active elements
                    """.formatted(timestamp);
                return new GetPromptResult(
                    "Active at: " + timestamp,
                    List.of(new PromptMessage(Role.USER, new TextContent(prompt)))
                );
            }
        );
    }

    /**
     * Prompt for configuring timeline visualization
     */
    @Bean
    public SyncPromptSpecification configureVisualizationPrompt() {
        return new SyncPromptSpecification(
            new Prompt("configure-visualization", "Configure how the timeline is displayed including colors, zoom, and filters", List.of(
                new PromptArgument("action", "Action to perform: 'filter', 'highlight', 'zoom', 'colors', or 'reset'", true),
                new PromptArgument("target", "Target elements or values for the action (e.g., EM names, colors, zoom level)", false)
            )),
            (exchange, request) -> {
                String action = getArgument(request.arguments(), "action", "reset");
                String target = getArgument(request.arguments(), "target", "");
                log.info("MCP Prompt: configure-visualization requested - action={}, target={}", action, target);
                String prompt = """
                    Configure the timeline visualization:

                    Action: %s
                    Target: %s

                    Available tools for configuration:
                    - configureTimelineDisplay: Set colors (smColor, cmColor), showLabels, tickMode
                    - filterTimelineByEntities: Filter by EM IDs or names
                    - filterTimelineByTimeRange: Filter by time range
                    - highlightTimelineElements: Highlight specific EMs, SMs, or CMs
                    - zoomTimeline: Set zoom level and center/range
                    - resetTimelineConfig: Reset all configuration to defaults

                    Execute the appropriate tool based on the requested action.
                    """.formatted(action, target);
                return new GetPromptResult(
                    "Configure Visualization: " + action,
                    List.of(new PromptMessage(Role.USER, new TextContent(prompt)))
                );
            }
        );
    }

    private String getArgument(Map<String, Object> arguments, String key, String defaultValue) {
        if (arguments == null || !arguments.containsKey(key)) {
            return defaultValue;
        }
        Object value = arguments.get(key);
        return value != null ? value.toString() : defaultValue;
    }

    private String getDefaultSystemPrompt() {
        return """
            You are an AI assistant for a Timeline Visualization system.

            The system tracks hierarchical time-bound intervals:
            - EM (Execution Module): Top-level tracked objects
            - SM (State Machine): Non-overlapping time intervals within EMs
            - CM (Concurrent Mode): Nested intervals within SMs that may extend beyond parent boundaries

            When users refer to "E1", "SM3", "CM7", they mean the NAME field, not the database ID.
            Use name-based lookup tools (getEMByName, getSMByName, getCMByName) for these queries.

            All timestamps are in UTC, ISO-8601 format (e.g., 2024-01-01T10:00:00Z).
            """;
    }
}
