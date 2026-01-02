package com.kk.timeline.dto;

import java.util.List;

/**
 * Timeline Configuration DTO for AI-driven visualization control.
 * This is returned by AI tools to configure the timeline display.
 */
public record TimelineConfigDTO(
    DisplayConfig display,
    FeatureConfig features,
    FilterConfig filter,
    ZoomConfig zoom,
    HighlightConfig highlight
) {
    public record DisplayConfig(
        int entityHeight,
        int smHeight,
        int cmHeight,
        String entityColor,
        String smColor,
        String cmColor,
        boolean showLabels,
        boolean showTicks,
        String tickMode  // "auto", "major", "minor", "none"
    ) {
        public static DisplayConfig defaults() {
            return new DisplayConfig(30, 20, 14, "#4a90d9", "#7fb069", "#e07b53", true, true, "auto");
        }
    }

    public record FeatureConfig(
        boolean zoomEnabled,
        boolean filterEnabled,
        boolean tooltipEnabled,
        boolean markerEnabled,
        boolean panEnabled
    ) {
        public static FeatureConfig defaults() {
            return new FeatureConfig(true, true, true, true, false);
        }
    }

    public record FilterConfig(
        List<Long> entityIds,    // null = show all
        List<Long> smIds,
        List<Long> cmIds,
        List<String> entityNames,
        TimeRange timeRange
    ) {
        public static FilterConfig showAll() {
            return new FilterConfig(null, null, null, null, null);
        }
    }

    public record ZoomConfig(
        double level,          // 1.0 = 100%, 2.0 = 200% zoom
        String centerTime,     // ISO timestamp to center on
        TimeRange timeRange    // Specific range to show
    ) {
        public static ZoomConfig defaults() {
            return new ZoomConfig(1.0, null, null);
        }
    }

    public record TimeRange(
        String start,  // ISO timestamp
        String end
    ) {}

    public record HighlightConfig(
        List<Long> entityIds,
        List<Long> smIds,
        List<Long> cmIds,
        String highlightColor,
        double dimOpacity  // 0-1
    ) {
        public static HighlightConfig none() {
            return new HighlightConfig(List.of(), List.of(), List.of(), "#ffcc00", 0.3);
        }
    }

    public static TimelineConfigDTO defaults() {
        return new TimelineConfigDTO(
            DisplayConfig.defaults(),
            FeatureConfig.defaults(),
            FilterConfig.showAll(),
            ZoomConfig.defaults(),
            HighlightConfig.none()
        );
    }
}
