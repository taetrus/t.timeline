package com.kk.timeline.ai;

import com.kk.timeline.dto.UIGenerationResult;
import com.kk.timeline.service.TimelineService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.stereotype.Component;

/**
 * AI tools for generating dynamic timeline UI components.
 * These tools allow the AI to generate JSX code that will be rendered in the frontend.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class TimelineUITools {

    private final TimelineService timelineService;

    @Tool(
        name = "generateTimelineUI",
        description = """
            Generate a custom timeline visualization component as JSX code.
            The generated code will be dynamically rendered in the browser.

            IMPORTANT CONSTRAINTS:
            - Only use: React, SVG elements (rect, line, text, g, circle, path), basic HTML (div, span, p)
            - Available props: entities (array of Entity objects with stateMachines and concurrentModes)
            - Available hooks: useState, useEffect, useMemo, useCallback
            - DO NOT use: external imports, fetch/axios, localStorage, document manipulation
            - Return a single JSX expression (not a function declaration)

            Entity structure:
            - entity.id, entity.name
            - entity.stateMachines[]: { id, name, startTime, endTime, concurrentModes[] }
            - sm.concurrentModes[]: { id, name, startTime, endTime }

            Example simple output:
            <svg width={800} height={400}>
              {entities.map((e, i) => (
                <text key={e.id} x={10} y={30 + i * 20}>{e.name}</text>
              ))}
            </svg>
            """
    )
    public UIGenerationResult generateTimelineUI(
        @ToolParam(required = true, description = "Description of the desired UI visualization (e.g., 'horizontal timeline with zoom', 'grouped by entity with colors')")
        String uiDescription,
        @ToolParam(required = false, description = "Additional styling requirements")
        String styleRequirements
    ) {
        log.info("Generating timeline UI: {}", uiDescription);

        // The AI model will generate this content based on the description
        // This method returns a template that the AI should fill in
        // In practice, this tool is called by the AI and it generates the JSX

        String jsx = generateDefaultTimelineJsx();
        String css = generateDefaultTimelineCss();

        return new UIGenerationResult(
            jsx,
            css,
            "Generated timeline UI based on: " + uiDescription
        );
    }

    @Tool(
        name = "generateCustomVisualization",
        description = """
            Generate a completely custom visualization component.
            Use this for non-timeline visualizations like charts, graphs, or custom layouts.

            Same constraints as generateTimelineUI apply.
            """
    )
    public UIGenerationResult generateCustomVisualization(
        @ToolParam(required = true, description = "Type of visualization (e.g., 'bar chart', 'pie chart', 'gantt chart')")
        String visualizationType,
        @ToolParam(required = true, description = "What data to visualize")
        String dataDescription,
        @ToolParam(required = false, description = "Color scheme or styling")
        String styling
    ) {
        log.info("Generating custom visualization: {} for {}", visualizationType, dataDescription);

        String jsx = generateVisualizationJsx(visualizationType, dataDescription);
        String css = "";

        return new UIGenerationResult(
            jsx,
            css,
            "Generated " + visualizationType + " visualization"
        );
    }

    private String generateDefaultTimelineJsx() {
        return """
            <svg width={1000} height={entities.length * 80 + 100} style={{background: '#fafafa', border: '1px solid #ddd'}}>
              {/* Timeline axis */}
              <line x1={120} y1={30} x2={950} y2={30} stroke="#999" strokeWidth={1} />

              {/* Entities */}
              {entities.map((entity, entityIndex) => {
                const yOffset = 50 + entityIndex * 80;
                return (
                  <g key={entity.id}>
                    {/* Entity label */}
                    <text x={10} y={yOffset + 15} fontSize={14} fontWeight="bold" fill="#333">
                      {entity.name}
                    </text>

                    {/* State Machines */}
                    {entity.stateMachines.map((sm, smIndex) => (
                      <g key={sm.id}>
                        <rect
                          x={120 + smIndex * 100}
                          y={yOffset}
                          width={90}
                          height={30}
                          fill="#FF6B6B"
                          stroke="#C92A2A"
                          strokeWidth={2}
                          rx={4}
                        />
                        <text
                          x={120 + smIndex * 100 + 45}
                          y={yOffset + 18}
                          fontSize={12}
                          fill="white"
                          textAnchor="middle"
                        >
                          {sm.name}
                        </text>
                      </g>
                    ))}
                  </g>
                );
              })}
            </svg>
            """;
    }

    private String generateVisualizationJsx(String type, String dataDesc) {
        return """
            <svg width={600} height={400} style={{background: '#fff', border: '1px solid #ddd'}}>
              <text x={300} y={30} textAnchor="middle" fontSize={16} fontWeight="bold">
                %s
              </text>
              <text x={300} y={200} textAnchor="middle" fontSize={14} fill="#666">
                Visualization for: %s
              </text>
              {entities.map((e, i) => (
                <rect
                  key={e.id}
                  x={50 + i * 70}
                  y={250}
                  width={60}
                  height={e.stateMachines.length * 20}
                  fill="#4F46E5"
                  rx={4}
                />
              ))}
            </svg>
            """.formatted(type, dataDesc);
    }

    private String generateDefaultTimelineCss() {
        return "";
    }
}
