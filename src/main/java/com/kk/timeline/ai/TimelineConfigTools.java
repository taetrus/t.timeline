package com.kk.timeline.ai;

import com.kk.timeline.dto.TimelineConfigDTO;
import com.kk.timeline.dto.TimelineConfigDTO.*;
import com.kk.timeline.service.TimelineService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * AI tools for configuring the timeline visualization.
 * These tools return TimelineConfig objects that control how the timeline is displayed.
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
            @ToolParam(description = "Tick mode: 'auto', 'major', 'minor', or 'none'") String tickMode
    ) {
        log.info("Configuring timeline display: smColor={}, cmColor={}, showLabels={}, tickMode={}",
                smColor, cmColor, showLabels, tickMode);

        DisplayConfig display = new DisplayConfig(
                30, 20, 14, "#4a90d9",
                smColor != null ? smColor : "#7fb069",
                cmColor != null ? cmColor : "#e07b53",
                showLabels, true, tickMode != null ? tickMode : "auto"
        );

        return new TimelineConfigDTO(
                display,
                FeatureConfig.defaults(),
                FilterConfig.showAll(),
                ZoomConfig.defaults(),
                HighlightConfig.none()
        );
    }

    @Tool(name = "filterTimelineByEntities", description = """
        Filter the timeline to show only specific entities.
        Returns a TimelineConfig object that will filter the display.
        Use this when the user wants to focus on specific entities by ID or name.
        """)
    public TimelineConfigDTO filterTimelineByEntities(
            @ToolParam(description = "List of entity IDs to show (empty list shows all)", required = false) List<Long> entityIds,
            @ToolParam(description = "List of entity names to filter by (partial match supported)", required = false) List<String> entityNames
    ) {
        log.info("Filtering timeline by entities: ids={}, names={}", entityIds, entityNames);

        FilterConfig filter = new FilterConfig(
                entityIds != null && !entityIds.isEmpty() ? entityIds : null,
                null, null,
                entityNames != null && !entityNames.isEmpty() ? entityNames : null,
                null
        );

        return new TimelineConfigDTO(
                DisplayConfig.defaults(),
                FeatureConfig.defaults(),
                filter,
                ZoomConfig.defaults(),
                HighlightConfig.none()
        );
    }

    @Tool(name = "filterTimelineByTimeRange", description = """
        Filter the timeline to show only events within a specific time range.
        Returns a TimelineConfig object that will filter by time.
        Use this when the user wants to focus on a specific time period.
        """)
    public TimelineConfigDTO filterTimelineByTimeRange(
            @ToolParam(description = "Start time in ISO-8601 format (e.g., '2024-01-01T10:00:00Z')") String startTime,
            @ToolParam(description = "End time in ISO-8601 format (e.g., '2024-01-01T11:00:00Z')") String endTime
    ) {
        log.info("Filtering timeline by time range: {} to {}", startTime, endTime);

        TimeRange timeRange = new TimeRange(startTime, endTime);
        FilterConfig filter = new FilterConfig(null, null, null, null, timeRange);

        return new TimelineConfigDTO(
                DisplayConfig.defaults(),
                FeatureConfig.defaults(),
                filter,
                ZoomConfig.defaults(),
                HighlightConfig.none()
        );
    }

    @Tool(name = "highlightTimelineElements", description = """
        Highlight specific elements on the timeline.
        Returns a TimelineConfig object that will highlight specified entities, SMs, or CMs.
        Use this when the user wants to draw attention to specific elements.
        """)
    public TimelineConfigDTO highlightTimelineElements(
            @ToolParam(description = "List of entity IDs to highlight", required = false) List<Long> entityIds,
            @ToolParam(description = "List of SM IDs to highlight", required = false) List<Long> smIds,
            @ToolParam(description = "List of CM IDs to highlight", required = false) List<Long> cmIds,
            @ToolParam(description = "Highlight color (hex format)", required = false) String highlightColor
    ) {
        log.info("Highlighting timeline elements: entities={}, sms={}, cms={}", entityIds, smIds, cmIds);

        HighlightConfig highlight = new HighlightConfig(
                entityIds != null ? entityIds : List.of(),
                smIds != null ? smIds : List.of(),
                cmIds != null ? cmIds : List.of(),
                highlightColor != null ? highlightColor : "#ffcc00",
                0.3
        );

        return new TimelineConfigDTO(
                DisplayConfig.defaults(),
                FeatureConfig.defaults(),
                FilterConfig.showAll(),
                ZoomConfig.defaults(),
                highlight
        );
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
            @ToolParam(description = "End time to show", required = false) String rangeEnd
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

        return new TimelineConfigDTO(
                DisplayConfig.defaults(),
                FeatureConfig.defaults(),
                FilterConfig.showAll(),
                zoom,
                HighlightConfig.none()
        );
    }

    @Tool(name = "resetTimelineConfig", description = """
        Reset the timeline configuration to default settings.
        Returns a default TimelineConfig object.
        Use this when the user wants to clear all filters, highlights, and zoom.
        """)
    public TimelineConfigDTO resetTimelineConfig() {
        log.info("Resetting timeline configuration to defaults");
        return TimelineConfigDTO.defaults();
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
            @ToolParam(description = "Entity IDs to show (null for all)", required = false) List<Long> filterEntityIds,
            @ToolParam(description = "Entity IDs to highlight", required = false) List<Long> highlightEntityIds
    ) {
        log.info("Creating custom timeline config");

        DisplayConfig display = new DisplayConfig(
                30, 20, 14, "#4a90d9",
                smColor != null ? smColor : "#7fb069",
                cmColor != null ? cmColor : "#e07b53",
                showLabels, true, "auto"
        );

        FilterConfig filter = new FilterConfig(
                filterEntityIds,
                null, null, null, null
        );

        ZoomConfig zoom = new ZoomConfig(
                Math.max(0.5, Math.min(5.0, zoomLevel)),
                null, null
        );

        HighlightConfig highlight = new HighlightConfig(
                highlightEntityIds != null ? highlightEntityIds : List.of(),
                List.of(), List.of(),
                "#ffcc00", 0.3
        );

        return new TimelineConfigDTO(display, FeatureConfig.defaults(), filter, zoom, highlight);
    }
}
