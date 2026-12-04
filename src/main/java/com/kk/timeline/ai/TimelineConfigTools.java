package com.kk.timeline.ai;

import com.kk.timeline.dto.TimelineConfigDTO;
import com.kk.timeline.dto.TimelineConfigDTO.*;
import com.kk.timeline.service.TimelineService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.model.ToolContext;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeParseException;
import java.util.List;

/**
 * AI tools for configuring the timeline visualization.
 * These tools return TimelineConfig objects that control how the timeline is displayed.
 * Each tool also records its result in the chat request's {@link ConfigCapture}, so the UI
 * gets the config as built here, not as the model retypes it.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class TimelineConfigTools {

    private final TimelineService timelineService;

    @Tool(name = "configureTimelineDisplay", description = """
        Configure the visual appearance of the timeline including colors, heights, and label visibility.
        Returns a TimelineConfig object with the specified display settings.
        Use this when the user wants to change colors, sizes, or show/hide labels.
        """)
    public TimelineConfigDTO configureTimelineDisplay(
            @ToolParam(description = "Color for SM blocks (hex format, e.g., '#FF6B6B')") String smColor,
            @ToolParam(description = "Color for CM blocks (hex format, e.g., '#A78BFA')") String cmColor,
            @ToolParam(description = "Whether to show labels on timeline elements") boolean showLabels,
            @ToolParam(description = "Tick mode: 'auto', 'major', 'minor', or 'none'") String tickMode,
            ToolContext toolContext
    ) {
        log.info("Configuring timeline display: smColor={}, cmColor={}, showLabels={}, tickMode={}",
                smColor, cmColor, showLabels, tickMode);

        DisplayConfig display = new DisplayConfig(
                30, 20, 14, "#4a90d9",
                smColor != null ? smColor : "#7fb069",
                cmColor != null ? cmColor : "#e07b53",
                showLabels, true, tickMode != null ? tickMode : "auto"
        );

        return ConfigCapture.capture(toolContext, new TimelineConfigDTO(
                display,
                FeatureConfig.defaults(),
                FilterConfig.showAll(),
                ZoomConfig.defaults(),
                HighlightConfig.none()
        ));
    }

    @Tool(name = "filterTimelineByEntities", description = """
        Filter the timeline to show only specific EMs (top-level entities).
        Returns a TimelineConfig object that will filter the display.
        Use this when the user wants to focus on specific EMs by ID or name.
        """)
    public TimelineConfigDTO filterTimelineByEntities(
            @ToolParam(description = "List of EM IDs to show (empty list shows all)", required = false) List<Long> emIds,
            @ToolParam(description = "List of EM names to filter by (e.g., 'EM1', 'EM3')", required = false) List<String> emNames,
            ToolContext toolContext
    ) {
        log.info("Filtering timeline by EMs: ids={}, names={}", emIds, emNames);

        FilterConfig filter = new FilterConfig(
                emIds != null && !emIds.isEmpty() ? emIds : null,
                null, null,
                emNames != null && !emNames.isEmpty() ? emNames : null,
                null
        );

        return ConfigCapture.capture(toolContext, new TimelineConfigDTO(
                DisplayConfig.defaults(),
                FeatureConfig.defaults(),
                filter,
                ZoomConfig.defaults(),
                HighlightConfig.none()
        ));
    }

    @Tool(name = "filterTimelineByTimeRange", description = """
        Filter the timeline to show only events within a specific time range.
        Returns a TimelineConfig object that will filter by time.
        Use this when the user wants to focus on a specific time period.
        Accepts flexible time formats: ISO-8601, or local time like '10:30', '10:30:00', '14:45'.
        """)
    public TimelineConfigDTO filterTimelineByTimeRange(
            @ToolParam(description = "Start time - accepts ISO-8601 (e.g., '2024-01-01T10:00:00Z') or local time (e.g., '10:30', '10:30:00')") String startTime,
            @ToolParam(description = "End time - accepts ISO-8601 (e.g., '2024-01-01T11:00:00Z') or local time (e.g., '11:30', '11:30:00')") String endTime,
            ToolContext toolContext
    ) {
        String parsedStart = parseFlexibleTime(startTime);
        String parsedEnd = parseFlexibleTime(endTime);

        log.info("Filtering timeline by time range: {} to {} (parsed: {} to {})",
                startTime, endTime, parsedStart, parsedEnd);

        TimeRange timeRange = new TimeRange(parsedStart, parsedEnd);
        FilterConfig filter = new FilterConfig(null, null, null, null, timeRange);

        return ConfigCapture.capture(toolContext, new TimelineConfigDTO(
                DisplayConfig.defaults(),
                FeatureConfig.defaults(),
                filter,
                ZoomConfig.defaults(),
                HighlightConfig.none()
        ));
    }

    /**
     * Parse flexible time formats into ISO-8601.
     * Accepts:
     * - Full ISO-8601: "2024-01-01T10:00:00Z" (returned as-is)
     * - Time only (HH:mm or HH:mm:ss): "10:30", "10:30:00" (converted to today's date in server timezone, then to UTC)
     *
     * The conversion uses the server's timezone to match how the frontend displays times
     * (frontend uses toLocaleTimeString which shows local time).
     */
    private String parseFlexibleTime(String timeStr) {
        if (timeStr == null || timeStr.isBlank()) {
            return timeStr;
        }

        String trimmed = timeStr.trim();

        // If it already looks like ISO-8601 (contains 'T'), return as-is
        if (trimmed.contains("T")) {
            return trimmed;
        }

        // Try to parse as local time (HH:mm or HH:mm:ss)
        try {
            LocalTime localTime;
            if (trimmed.contains(":")) {
                String[] parts = trimmed.split(":");
                if (parts.length == 2) {
                    // HH:mm format
                    localTime = LocalTime.of(Integer.parseInt(parts[0]), Integer.parseInt(parts[1]));
                } else if (parts.length == 3) {
                    // HH:mm:ss format
                    localTime = LocalTime.of(
                            Integer.parseInt(parts[0]),
                            Integer.parseInt(parts[1]),
                            Integer.parseInt(parts[2].split("\\.")[0]) // Handle fractional seconds
                    );
                } else {
                    return trimmed; // Unrecognized format
                }

                // Convert to today's date in server timezone, then to UTC ISO-8601
                // This matches how Instant.now() generates timestamps for the data
                ZonedDateTime zonedDateTime = ZonedDateTime.of(
                        LocalDate.now(),
                        localTime,
                        ZoneId.systemDefault()
                );
                String result = zonedDateTime.toInstant().toString();
                log.info("Parsed time '{}' -> '{}' (timezone: {})", timeStr, result, ZoneId.systemDefault());
                return result;
            }
        } catch (NumberFormatException | DateTimeParseException e) {
            log.warn("Could not parse time '{}', using as-is: {}", timeStr, e.getMessage());
        }

        return trimmed;
    }

    @Tool(name = "highlightTimelineElements", description = """
        Highlight specific elements on the timeline.
        Returns a TimelineConfig object that will highlight specified EMs, SMs, or CMs.
        Use this when the user wants to draw attention to specific elements.
        """)
    public TimelineConfigDTO highlightTimelineElements(
            @ToolParam(description = "List of EM IDs to highlight", required = false) List<Long> emIds,
            @ToolParam(description = "List of SM IDs to highlight", required = false) List<Long> smIds,
            @ToolParam(description = "List of CM IDs to highlight", required = false) List<Long> cmIds,
            @ToolParam(description = "Highlight color (hex format)", required = false) String highlightColor,
            ToolContext toolContext
    ) {
        log.info("Highlighting timeline elements: ems={}, sms={}, cms={}", emIds, smIds, cmIds);

        HighlightConfig highlight = new HighlightConfig(
                emIds != null ? emIds : List.of(),
                smIds != null ? smIds : List.of(),
                cmIds != null ? cmIds : List.of(),
                highlightColor != null ? highlightColor : "#ffcc00",
                0.3
        );

        return ConfigCapture.capture(toolContext, new TimelineConfigDTO(
                DisplayConfig.defaults(),
                FeatureConfig.defaults(),
                FilterConfig.showAll(),
                ZoomConfig.defaults(),
                highlight
        ));
    }

    @Tool(name = "zoomTimeline", description = """
        Zoom the timeline to a specific level or time range.
        Returns a TimelineConfig object with zoom settings.
        Use this when the user wants to zoom in/out or focus on a specific time period.
        """)
    public TimelineConfigDTO zoomTimeline(
            @ToolParam(description = "Zoom level (1.0 = 100%, 2.0 = 200%, etc.)") double zoomLevel,
            @ToolParam(description = "ISO timestamp to center the view on", required = false) String centerTime,
            @ToolParam(description = "Start time to show", required = false) String rangeStart,
            @ToolParam(description = "End time to show", required = false) String rangeEnd,
            ToolContext toolContext
    ) {
        log.info("Zooming timeline: level={}, center={}, range={} to {}", zoomLevel, centerTime, rangeStart, rangeEnd);

        TimeRange timeRange = null;
        if (rangeStart != null && rangeEnd != null) {
            timeRange = new TimeRange(rangeStart, rangeEnd);
        }

        ZoomConfig zoom = new ZoomConfig(
                Math.max(0.5, Math.min(5.0, zoomLevel)), // Clamp between 0.5x and 5x
                centerTime,
                timeRange
        );

        return ConfigCapture.capture(toolContext, new TimelineConfigDTO(
                DisplayConfig.defaults(),
                FeatureConfig.defaults(),
                FilterConfig.showAll(),
                zoom,
                HighlightConfig.none()
        ));
    }

    @Tool(name = "resetTimelineConfig", description = """
        Reset the timeline configuration to default settings.
        Returns a default TimelineConfig object.
        Use this when the user wants to clear all filters, highlights, and zoom.
        """)
    public TimelineConfigDTO resetTimelineConfig(ToolContext toolContext) {
        log.info("Resetting timeline configuration to defaults");
        return ConfigCapture.capture(toolContext, TimelineConfigDTO.defaults());
    }

    @Tool(name = "createCustomTimelineConfig", description = """
        Create a fully customized timeline configuration.
        Returns a TimelineConfig object with all specified settings.
        Use this for complex configuration requests that combine multiple settings.
        """)
    public TimelineConfigDTO createCustomTimelineConfig(
            @ToolParam(description = "SM block color") String smColor,
            @ToolParam(description = "CM block color") String cmColor,
            @ToolParam(description = "Show labels") boolean showLabels,
            @ToolParam(description = "Zoom level (1.0 = 100%)") double zoomLevel,
            @ToolParam(description = "EM IDs to show (null for all)", required = false) List<Long> filterEmIds,
            @ToolParam(description = "EM IDs to highlight", required = false) List<Long> highlightEmIds,
            ToolContext toolContext
    ) {
        log.info("Creating custom timeline config");

        DisplayConfig display = new DisplayConfig(
                30, 20, 14, "#4a90d9",
                smColor != null ? smColor : "#7fb069",
                cmColor != null ? cmColor : "#e07b53",
                showLabels, true, "auto"
        );

        FilterConfig filter = new FilterConfig(
                filterEmIds,
                null, null, null, null
        );

        ZoomConfig zoom = new ZoomConfig(
                Math.max(0.5, Math.min(5.0, zoomLevel)),
                null, null
        );

        HighlightConfig highlight = new HighlightConfig(
                highlightEmIds != null ? highlightEmIds : List.of(),
                List.of(), List.of(),
                "#ffcc00", 0.3
        );

        return ConfigCapture.capture(toolContext, new TimelineConfigDTO(display, FeatureConfig.defaults(), filter, zoom, highlight));
    }
}
