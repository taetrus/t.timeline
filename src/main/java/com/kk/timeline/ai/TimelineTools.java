package com.kk.timeline.ai;

import com.kk.timeline.domain.CM;
import com.kk.timeline.domain.E;
import com.kk.timeline.domain.SM;
import com.kk.timeline.dto.TimelineJsxRequest;
import com.kk.timeline.service.TimelineService;
import lombok.RequiredArgsConstructor;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.List;
import java.util.regex.Pattern;

@Component
@RequiredArgsConstructor
public class TimelineTools {

    private static final int MAX_JSX_LENGTH = 5000;
    private static final List<Pattern> BLOCKED_JSX_PATTERNS = List.of(
        Pattern.compile("\\bimport\\b", Pattern.CASE_INSENSITIVE),
        Pattern.compile("\\bfetch\\b", Pattern.CASE_INSENSITIVE),
        Pattern.compile("\\beval\\b", Pattern.CASE_INSENSITIVE),
        Pattern.compile("\\brequire\\b", Pattern.CASE_INSENSITIVE)
    );

    private final TimelineService timelineService;

    @Tool(
        name = "getAllEntities",
        description = "Get all entities in the timeline system"
    )
    public List<E> getAllEntities() {
        return timelineService.getAllEntities();
    }

    @Tool(
        name = "getEntityById",
        description = "Get a specific entity by its ID"
    )
    public E getEntityById(
        @ToolParam(required = true, description = "The ID of the entity to retrieve")
        Long id
    ) {
        return timelineService.getEntityById(id)
            .orElseThrow(() -> new IllegalArgumentException("Entity not found with ID: " + id));
    }

    @Tool(
        name = "getStateMachinesForEntity",
        description = "Get all state machines (SM) for a specific entity"
    )
    public List<SM> getStateMachinesForEntity(
        @ToolParam(required = true, description = "The ID of the entity whose SMs to retrieve")
        Long entityId
    ) {
        return timelineService.getStateMachinesForEntity(entityId);
    }

    @Tool(
        name = "getConcurrentModesForStateMachine",
        description = "Get all concurrent modes (CM) for a specific state machine"
    )
    public List<CM> getConcurrentModesForStateMachine(
        @ToolParam(required = true, description = "The ID of the SM whose CMs to retrieve")
        Long smId
    ) {
        return timelineService.getConcurrentModesForStateMachine(smId);
    }

    @Tool(
        name = "createEntity",
        description = "Create a new entity in the timeline system"
    )
    public E createEntity(
        @ToolParam(required = true, description = "The name of the entity to create")
        String name
    ) {
        return timelineService.createEntity(name);
    }

    @Tool(
        name = "createStateMachine",
        description = "Create a new SM for an entity. SMs must be non-overlapping and contiguous within an entity. Time format: ISO-8601 (e.g., 2024-01-01T10:00:00Z)"
    )
    public SM createStateMachine(
        @ToolParam(required = true, description = "The ID of the entity to create the SM for")
        Long entityId,
        @ToolParam(required = true, description = "The name of the SM")
        String name,
        @ToolParam(required = true, description = "Start time in ISO-8601 format (e.g., 2024-01-01T10:00:00Z)")
        String startTime,
        @ToolParam(required = true, description = "End time in ISO-8601 format (e.g., 2024-01-01T10:15:00Z)")
        String endTime
    ) {
        return timelineService.createStateMachine(
            entityId,
            name,
            Instant.parse(startTime),
            Instant.parse(endTime)
        );
    }

    @Tool(
        name = "createConcurrentMode",
        description = "Create a new CM within an SM. CMs must start at or after the SM start time but may extend beyond SM end time. Time format: ISO-8601 (e.g., 2024-01-01T10:00:00Z)"
    )
    public CM createConcurrentMode(
        @ToolParam(required = true, description = "The ID of the SM to create the CM within")
        Long smId,
        @ToolParam(required = true, description = "The name of the CM")
        String name,
        @ToolParam(required = true, description = "Start time in ISO-8601 format, must be >= parent SM start time")
        String startTime,
        @ToolParam(required = true, description = "End time in ISO-8601 format, may extend beyond parent SM end time")
        String endTime
    ) {
        return timelineService.createConcurrentMode(
            smId,
            name,
            Instant.parse(startTime),
            Instant.parse(endTime)
        );
    }

    @Tool(
        name = "generateTimelineJsx",
        description = "Generate a JSX snippet for displaying timeline data using the provided layout goal, sample data, and optional design hints."
    )
    public String generateTimelineJsx(
        @ToolParam(required = true, description = "Layout goal describing the desired visualization and call-to-action for the timeline.")
        TimelineJsxRequest request
    ) {
        if (request == null) {
            throw new IllegalArgumentException("Timeline JSX request is required.");
        }

        String layoutGoal = sanitizeInput(request.layoutGoal(), "Timeline overview");
        String dataSample = sanitizeInput(request.dataSample(), "[]");
        String designHints = sanitizeInput(request.designHints(), "");

        String jsxSnippet = """
            const TimelinePreview = ({ items }) => (
              <div className="timeline" aria-label="%s">
                {items.map((item, index) => (
                  <div key={index} className="timeline-row">
                    <div className="timeline-label">{item.label}</div>
                    <div className="timeline-range">
                      <span className="timeline-start">{item.start}</span>
                      <span className="timeline-end">{item.end}</span>
                    </div>
                    <div className="timeline-meta">{item.status || ''}</div>
                  </div>
                ))}
              </div>
            );

            const sampleItems = %s;

            export default function TimelineSection() {
              return (
                <section className="timeline-section">
                  <h2>%s</h2>
                  %s
                  <TimelinePreview items={sampleItems} />
                </section>
              );
            }
            """.formatted(
            layoutGoal,
            dataSample,
            layoutGoal,
            designHints.isBlank() ? "<></>" : "<p className=\"timeline-hints\">" + designHints + "</p>"
        );

        validateJsxOutput(jsxSnippet);
        return jsxSnippet;
    }

    private String sanitizeInput(String value, String fallback) {
        if (value == null || value.isBlank()) {
            return fallback;
        }
        return value.trim();
    }

    private void validateJsxOutput(String jsxSnippet) {
        if (jsxSnippet == null || jsxSnippet.isBlank()) {
            throw new IllegalArgumentException("Generated JSX is empty.");
        }

        if (jsxSnippet.length() > MAX_JSX_LENGTH) {
            throw new IllegalArgumentException("Generated JSX exceeds allowed length.");
        }

        BLOCKED_JSX_PATTERNS.forEach(pattern -> {
            if (pattern.matcher(jsxSnippet).find()) {
                throw new IllegalArgumentException("Generated JSX contains blocked content: " + pattern.pattern());
            }
        });
    }
}
