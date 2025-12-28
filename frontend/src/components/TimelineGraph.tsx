import { useState, useEffect, useRef } from 'react';
import { Entity } from '../types';
import './TimelineGraph.css';

interface TimelineGraphProps {
  entities: Entity[];
}

interface TimelineData {
  minTime: Date;
  maxTime: Date;
  totalDuration: number;
}

const TimelineGraph = ({ entities }: TimelineGraphProps) => {
  const [timelineData, setTimelineData] = useState<TimelineData | null>(null);
  const svgRef = useRef<SVGSVGElement>(null);

  useEffect(() => {
    if (entities.length === 0) return;

    // Calculate timeline bounds
    let minTime = new Date(8640000000000000); // Max date
    let maxTime = new Date(-8640000000000000); // Min date

    entities.forEach((entity) => {
      entity.stateMachines.forEach((sm) => {
        const smStart = new Date(sm.startTime);
        const smEnd = new Date(sm.endTime);
        if (smStart < minTime) minTime = smStart;
        if (smEnd > maxTime) maxTime = smEnd;
      });
    });

    const totalDuration = maxTime.getTime() - minTime.getTime();
    setTimelineData({ minTime, maxTime, totalDuration });
  }, [entities]);

  const getXPosition = (time: string, graphWidth: number): number => {
    if (!timelineData) return 0;
    const t = new Date(time).getTime();
    const offset = t - timelineData.minTime.getTime();
    return (offset / timelineData.totalDuration) * graphWidth;
  };

  const getWidth = (startTime: string, endTime: string, graphWidth: number): number => {
    const start = getXPosition(startTime, graphWidth);
    const end = getXPosition(endTime, graphWidth);
    return end - start;
  };

  const formatTime = (dateStr: string): string => {
    const date = new Date(dateStr);
    // Format as HH:MM:SS for minute/hour scale data
    return date.toISOString().split('T')[1].split('.')[0];
  };

  if (!timelineData || entities.length === 0) {
    return <div className="timeline-empty">No timeline data available</div>;
  }

  const ROW_HEIGHT = 80;
  const SM_HEIGHT = 30;
  const CM_HEIGHT = 20;
  const LABEL_WIDTH = 100;
  const TIMELINE_START = LABEL_WIDTH + 20;
  const SVG_WIDTH = 1200;
  const GRAPH_WIDTH = SVG_WIDTH - TIMELINE_START - 50;

  return (
    <div className="timeline-graph">
      <div className="timeline-header">
        <div className="timeline-legend">
          <div className="legend-item">
            <div className="legend-color sm-color"></div>
            <span>SM</span>
          </div>
          <div className="legend-item">
            <div className="legend-color cm-color"></div>
            <span>CM</span>
          </div>
        </div>
      </div>

      <svg
        ref={svgRef}
        className="timeline-svg"
        width={SVG_WIDTH}
        height={entities.length * ROW_HEIGHT + 100}
        style={{ border: '1px solid #ddd' }}
      >
        {/* Time axis */}
        <line
          x1={TIMELINE_START}
          y1="20"
          x2={TIMELINE_START + GRAPH_WIDTH}
          y2="20"
          stroke="#ccc"
          strokeWidth="2"
        />

        {/* Time labels */}
        <text x={TIMELINE_START} y="15" fontSize="12" fill="#666">
          {formatTime(timelineData.minTime.toISOString())}
        </text>
        <text x={TIMELINE_START + GRAPH_WIDTH} y="15" fontSize="12" fill="#666" textAnchor="end">
          {formatTime(timelineData.maxTime.toISOString())}
        </text>

        {/* Render each entity */}
        {entities.map((entity, entityIndex) => {
          const yOffset = 50 + entityIndex * ROW_HEIGHT;

          return (
            <g key={entity.id}>
              {/* Entity label */}
              <text
                x="10"
                y={yOffset + SM_HEIGHT / 2}
                fontSize="14"
                fontWeight="bold"
                fill="#333"
                dominantBaseline="middle"
              >
                {entity.name}
              </text>

              {/* Entity baseline */}
              <line
                x1={TIMELINE_START}
                y1={yOffset + SM_HEIGHT / 2}
                x2={TIMELINE_START + GRAPH_WIDTH}
                y2={yOffset + SM_HEIGHT / 2}
                stroke="#e0e0e0"
                strokeWidth="1"
                strokeDasharray="4"
              />

              {/* State Machines */}
              {entity.stateMachines.map((sm) => {
                const xStart = TIMELINE_START + getXPosition(sm.startTime, GRAPH_WIDTH);
                const width = getWidth(sm.startTime, sm.endTime, GRAPH_WIDTH);

                return (
                  <g key={sm.id}>
                    {/* SM rectangle */}
                    <rect
                      x={xStart}
                      y={yOffset}
                      width={width}
                      height={SM_HEIGHT}
                      fill="#FF6B6B"
                      stroke="#C92A2A"
                      strokeWidth="2"
                      rx="4"
                      className="sm-rect"
                    />

                    {/* SM label */}
                    <text
                      x={xStart + width / 2}
                      y={yOffset + SM_HEIGHT / 2}
                      fontSize="12"
                      fill="white"
                      fontWeight="bold"
                      textAnchor="middle"
                      dominantBaseline="middle"
                    >
                      {sm.name}
                    </text>

                    {/* Concurrent Modes */}
                    {sm.concurrentModes.map((cm, cmIndex) => {
                      const cmXStart = TIMELINE_START + getXPosition(cm.startTime, GRAPH_WIDTH);
                      const cmWidth = getWidth(cm.startTime, cm.endTime, GRAPH_WIDTH);
                      const cmYOffset = yOffset + SM_HEIGHT + 5 + cmIndex * (CM_HEIGHT + 2);

                      return (
                        <g key={cm.id}>
                          {/* CM rectangle */}
                          <rect
                            x={cmXStart}
                            y={cmYOffset}
                            width={cmWidth}
                            height={CM_HEIGHT}
                            fill="#A78BFA"
                            stroke="#7C3AED"
                            strokeWidth="1.5"
                            rx="3"
                            className="cm-rect"
                          />

                          {/* CM label */}
                          <text
                            x={cmXStart + cmWidth / 2}
                            y={cmYOffset + CM_HEIGHT / 2}
                            fontSize="10"
                            fill="white"
                            textAnchor="middle"
                            dominantBaseline="middle"
                          >
                            {cm.name}
                          </text>
                        </g>
                      );
                    })}
                  </g>
                );
              })}
            </g>
          );
        })}
      </svg>

      <div className="timeline-info">
        <p>
          <strong>Timeline Range:</strong> {formatTime(timelineData.minTime.toISOString())} to{' '}
          {formatTime(timelineData.maxTime.toISOString())}
        </p>
        <p>
          <strong>Duration:</strong> {Math.round((timelineData.maxTime.getTime() - timelineData.minTime.getTime()) / 60000)} minutes
        </p>
        <p>
          <strong>Total Entities:</strong> {entities.length}
        </p>
        <p>
          <strong>Total SMs:</strong>{' '}
          {entities.reduce((sum, e) => sum + e.stateMachines.length, 0)}
        </p>
        <p>
          <strong>Total CMs:</strong>{' '}
          {entities.reduce(
            (sum, e) =>
              sum + e.stateMachines.reduce((s, sm) => s + sm.concurrentModes.length, 0),
            0
          )}
        </p>
      </div>
    </div>
  );
};

export default TimelineGraph;
