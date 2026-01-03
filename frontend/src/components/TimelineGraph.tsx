import { useState, useEffect, useRef, useCallback } from 'react';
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

interface TickIntervals {
  major: number; // milliseconds
  minor: number; // milliseconds
}

interface Tick {
  time: Date;
  position: number;
  isMajor: boolean;
  label?: string;
}

interface TooltipState {
  visible: boolean;
  x: number;
  y: number;
  time: string;
  delta?: string;
  deltaMs?: number;
  entityName?: string;
  smName?: string;
  cmName?: string;
}

interface HitInfo {
  entityName?: string;
  smName?: string;
  cmName?: string;
}

interface MarkerState {
  active: boolean;
  time: Date | null;
  xPosition: number;
}

// Format time delta as ±MM:SS or ±H:MM:SS
const formatDelta = (deltaMs: number): string => {
  const sign = deltaMs >= 0 ? '+' : '-';
  const absDelta = Math.abs(deltaMs);
  const totalSeconds = Math.floor(absDelta / 1000);
  const hours = Math.floor(totalSeconds / 3600);
  const minutes = Math.floor((totalSeconds % 3600) / 60);
  const seconds = totalSeconds % 60;

  if (hours > 0) {
    return `${sign}${hours}:${minutes.toString().padStart(2, '0')}:${seconds.toString().padStart(2, '0')}`;
  }
  return `${sign}${minutes}:${seconds.toString().padStart(2, '0')}`;
};

// Calculate appropriate tick intervals based on total duration
const calculateTickIntervals = (durationMs: number): TickIntervals => {
  const durationMinutes = durationMs / 60000;

  if (durationMinutes < 10) {
    return { major: 60000, minor: 15000 }; // 1 min major, 15 sec minor
  } else if (durationMinutes < 30) {
    return { major: 300000, minor: 60000 }; // 5 min major, 1 min minor
  } else if (durationMinutes < 60) {
    return { major: 600000, minor: 120000 }; // 10 min major, 2 min minor
  } else {
    return { major: 900000, minor: 300000 }; // 15 min major, 5 min minor
  }
};

// Generate tick marks for the timeline
const generateTicks = (
  minTime: Date,
  maxTime: Date,
  intervals: TickIntervals,
  graphWidth: number
): Tick[] => {
  const ticks: Tick[] = [];
  const totalDuration = maxTime.getTime() - minTime.getTime();

  // Round start time down to nearest minor interval
  const startMs = Math.floor(minTime.getTime() / intervals.minor) * intervals.minor;

  for (let timeMs = startMs; timeMs <= maxTime.getTime(); timeMs += intervals.minor) {
    if (timeMs < minTime.getTime()) continue;

    const isMajor = timeMs % intervals.major === 0;
    const position = ((timeMs - minTime.getTime()) / totalDuration) * graphWidth;
    const time = new Date(timeMs);

    // Format label for major ticks
    let label: string | undefined;
    if (isMajor) {
      const hours = time.getUTCHours().toString().padStart(2, '0');
      const minutes = time.getUTCMinutes().toString().padStart(2, '0');
      label = `${hours}:${minutes}`;
    }

    ticks.push({ time, position, isMajor, label });
  }

  return ticks;
};

const TimelineGraph = ({ entities }: TimelineGraphProps) => {
  const [timelineData, setTimelineData] = useState<TimelineData | null>(null);
  const [tooltip, setTooltip] = useState<TooltipState>({
    visible: false,
    x: 0,
    y: 0,
    time: '',
  });
  const [marker, setMarker] = useState<MarkerState>({
    active: false,
    time: null,
    xPosition: 0,
  });
  const svgRef = useRef<SVGSVGElement>(null);
  const containerRef = useRef<HTMLDivElement>(null);

  // Clear marker function
  const clearMarker = useCallback(() => {
    setMarker({ active: false, time: null, xPosition: 0 });
  }, []);

  // Esc key listener to clear marker
  useEffect(() => {
    const handleKeyDown = (e: KeyboardEvent) => {
      if (e.key === 'Escape' && marker.active) {
        clearMarker();
      }
    };

    window.addEventListener('keydown', handleKeyDown);
    return () => window.removeEventListener('keydown', handleKeyDown);
  }, [marker.active, clearMarker]);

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

  // Layout constants
  const ROW_HEIGHT = 80;
  const SM_HEIGHT = 30;
  const CM_HEIGHT = 20;
  const LABEL_WIDTH = 100;
  const TIMELINE_START = LABEL_WIDTH + 20;
  const SVG_WIDTH = 1200;
  const GRAPH_WIDTH = SVG_WIDTH - TIMELINE_START - 50;

  // Calculate time from x position
  const getTimeFromX = (x: number): Date | null => {
    if (!timelineData) return null;
    const relativeX = x - TIMELINE_START;
    if (relativeX < 0 || relativeX > GRAPH_WIDTH) return null;
    const ratio = relativeX / GRAPH_WIDTH;
    const timeMs = timelineData.minTime.getTime() + ratio * timelineData.totalDuration;
    return new Date(timeMs);
  };

  // Detect which element (if any) is under the cursor
  const getHitInfo = (x: number, y: number): HitInfo => {
    const result: HitInfo = {};
    const relativeX = x - TIMELINE_START;

    for (let entityIndex = 0; entityIndex < entities.length; entityIndex++) {
      const entity = entities[entityIndex];
      const yOffset = 50 + entityIndex * ROW_HEIGHT;

      for (const sm of entity.stateMachines) {
        const smXStart = getXPosition(sm.startTime, GRAPH_WIDTH);
        const smWidth = getWidth(sm.startTime, sm.endTime, GRAPH_WIDTH);
        const smYStart = yOffset;
        const smYEnd = yOffset + SM_HEIGHT;

        // Check if cursor is over this SM
        if (
          relativeX >= smXStart &&
          relativeX <= smXStart + smWidth &&
          y >= smYStart &&
          y <= smYEnd
        ) {
          result.entityName = entity.name;
          result.smName = sm.name;
        }

        // Check CMs
        for (let cmIndex = 0; cmIndex < sm.concurrentModes.length; cmIndex++) {
          const cm = sm.concurrentModes[cmIndex];
          const cmXStart = getXPosition(cm.startTime, GRAPH_WIDTH);
          const cmWidth = getWidth(cm.startTime, cm.endTime, GRAPH_WIDTH);
          const cmYStart = yOffset + SM_HEIGHT + 5 + cmIndex * (CM_HEIGHT + 2);
          const cmYEnd = cmYStart + CM_HEIGHT;

          if (
            relativeX >= cmXStart &&
            relativeX <= cmXStart + cmWidth &&
            y >= cmYStart &&
            y <= cmYEnd
          ) {
            result.entityName = entity.name;
            result.smName = sm.name;
            result.cmName = cm.name;
          }
        }
      }
    }

    return result;
  };

  // Mouse move handler
  const handleMouseMove = (e: React.MouseEvent<SVGSVGElement>) => {
    if (!svgRef.current || !timelineData) return;

    const rect = svgRef.current.getBoundingClientRect();
    const x = e.clientX - rect.left;
    const y = e.clientY - rect.top;

    // Only show tooltip when over the graph area
    if (x < TIMELINE_START || x > TIMELINE_START + GRAPH_WIDTH) {
      setTooltip((prev) => ({ ...prev, visible: false }));
      return;
    }

    const time = getTimeFromX(x);
    if (!time) {
      setTooltip((prev) => ({ ...prev, visible: false }));
      return;
    }

    const hitInfo = getHitInfo(x, y);
    const timeStr = time.toISOString().split('T')[1].split('.')[0]; // HH:MM:SS

    // Calculate delta if marker is active
    let delta: string | undefined;
    let deltaMs: number | undefined;
    if (marker.active && marker.time) {
      deltaMs = time.getTime() - marker.time.getTime();
      delta = formatDelta(deltaMs);
    }

    setTooltip({
      visible: true,
      x: e.clientX,
      y: e.clientY,
      time: timeStr,
      delta,
      deltaMs,
      ...hitInfo,
    });
  };

  // Mouse leave handler
  const handleMouseLeave = () => {
    setTooltip((prev) => ({ ...prev, visible: false }));
  };

  // Double-click handler to set marker
  const handleDoubleClick = (e: React.MouseEvent<SVGSVGElement>) => {
    if (!svgRef.current || !timelineData) return;

    const rect = svgRef.current.getBoundingClientRect();
    const x = e.clientX - rect.left;

    // Only set marker in graph area
    if (x < TIMELINE_START || x > TIMELINE_START + GRAPH_WIDTH) return;

    const time = getTimeFromX(x);
    if (!time) return;

    setMarker({
      active: true,
      time,
      xPosition: x,
    });
  };

  // Click handler to clear marker
  const handleClick = () => {
    if (marker.active) {
      clearMarker();
    }
  };

  if (!timelineData || entities.length === 0) {
    return <div className="timeline-empty">No timeline data available</div>;
  }

  return (
    <div className="timeline-graph" ref={containerRef}>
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
        style={{ cursor: marker.active ? 'crosshair' : 'default' }}
        onMouseMove={handleMouseMove}
        onMouseLeave={handleMouseLeave}
        onDoubleClick={handleDoubleClick}
        onClick={handleClick}
      >
        {/* Console-style progress bar patterns */}
        <defs>
          {/* SM striped pattern - bright amber with darker stripes */}
          <pattern id="smPattern" patternUnits="userSpaceOnUse" width="8" height="8" patternTransform="rotate(45)">
            <rect width="8" height="8" fill="#F5A623" />
            <rect width="4" height="8" fill="#D4922A" />
          </pattern>
          {/* CM striped pattern - darker amber with even darker stripes */}
          <pattern id="cmPattern" patternUnits="userSpaceOnUse" width="6" height="6" patternTransform="rotate(45)">
            <rect width="6" height="6" fill="#C4851C" />
            <rect width="3" height="6" fill="#9A6A16" />
          </pattern>
        </defs>

        {/* Time axis line */}
        <line
          x1={TIMELINE_START}
          y1="30"
          x2={TIMELINE_START + GRAPH_WIDTH}
          y2="30"
          stroke="#888888"
          strokeWidth="1"
          className="timeline-axis"
        />

        {/* Tick marks */}
        {(() => {
          const intervals = calculateTickIntervals(timelineData.totalDuration);
          const ticks = generateTicks(
            timelineData.minTime,
            timelineData.maxTime,
            intervals,
            GRAPH_WIDTH
          );

          return ticks.map((tick, index) => (
            <g key={index}>
              {/* Tick line */}
              <line
                x1={TIMELINE_START + tick.position}
                y1={tick.isMajor ? 18 : 24}
                x2={TIMELINE_START + tick.position}
                y2={30}
                stroke={tick.isMajor ? '#b3b3b3' : '#333333'}
                strokeWidth={tick.isMajor ? 1.5 : 1}
                className={tick.isMajor ? 'tick-major' : 'tick-minor'}
              />
              {/* Label for major ticks */}
              {tick.isMajor && tick.label && (
                <text
                  x={TIMELINE_START + tick.position}
                  y="12"
                  fontSize="10"
                  fill="#b3b3b3"
                  textAnchor="middle"
                  className="tick-label"
                >
                  {tick.label}
                </text>
              )}
            </g>
          ));
        })()}

        {/* Render each entity */}
        {entities.map((entity, entityIndex) => {
          const yOffset = 50 + entityIndex * ROW_HEIGHT;

          return (
            <g key={entity.id}>
              {/* Entity label - console style */}
              <text
                x="10"
                y={yOffset + SM_HEIGHT / 2}
                fontSize="13"
                fontFamily="monospace"
                fontWeight="bold"
                fill="#F5A623"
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
                stroke="#333333"
                strokeWidth="1"
                strokeDasharray="4"
              />

              {/* State Machines */}
              {entity.stateMachines.map((sm) => {
                const xStart = TIMELINE_START + getXPosition(sm.startTime, GRAPH_WIDTH);
                const width = getWidth(sm.startTime, sm.endTime, GRAPH_WIDTH);

                return (
                  <g key={sm.id}>
                    {/* SM rectangle - console progress bar style */}
                    <rect
                      x={xStart}
                      y={yOffset}
                      width={width}
                      height={SM_HEIGHT}
                      fill="url(#smPattern)"
                      stroke="#FFB83D"
                      strokeWidth="2"
                      className="sm-rect"
                    />
                    {/* SM bracket caps for console look */}
                    <text
                      x={xStart + 3}
                      y={yOffset + SM_HEIGHT / 2}
                      fontSize="14"
                      fill="#FFB83D"
                      fontFamily="monospace"
                      fontWeight="bold"
                      dominantBaseline="middle"
                    >[</text>
                    <text
                      x={xStart + width - 8}
                      y={yOffset + SM_HEIGHT / 2}
                      fontSize="14"
                      fill="#FFB83D"
                      fontFamily="monospace"
                      fontWeight="bold"
                      dominantBaseline="middle"
                    >]</text>

                    {/* SM label */}
                    <text
                      x={xStart + width / 2}
                      y={yOffset + SM_HEIGHT / 2}
                      fontSize="11"
                      fill="#121212"
                      fontFamily="monospace"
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
                          {/* CM rectangle - console progress bar style */}
                          <rect
                            x={cmXStart}
                            y={cmYOffset}
                            width={cmWidth}
                            height={CM_HEIGHT}
                            fill="url(#cmPattern)"
                            stroke="#D4962A"
                            strokeWidth="1.5"
                            className="cm-rect"
                          />

                          {/* CM label */}
                          <text
                            x={cmXStart + cmWidth / 2}
                            y={cmYOffset + CM_HEIGHT / 2}
                            fontSize="9"
                            fill="#ffffff"
                            fontFamily="monospace"
                            fontWeight="bold"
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

        {/* Marker line */}
        {marker.active && (
          <line
            x1={marker.xPosition}
            y1={30}
            x2={marker.xPosition}
            y2={entities.length * ROW_HEIGHT + 50}
            stroke="#FF6B6B"
            strokeWidth="2"
            strokeDasharray="6,3"
            className="marker-line"
          />
        )}
      </svg>

      {/* Tooltip */}
      {tooltip.visible && (
        <div
          className="timeline-tooltip"
          style={{
            left: tooltip.x + 10,
            top: tooltip.y - 10,
          }}
        >
          <div className="tooltip-time">{tooltip.time}</div>
          {tooltip.delta && (
            <div className={`tooltip-delta ${tooltip.deltaMs && tooltip.deltaMs >= 0 ? 'delta-positive' : 'delta-negative'}`}>
              Δ {tooltip.delta}
            </div>
          )}
          {(tooltip.entityName || tooltip.smName || tooltip.cmName) && (
            <div className="tooltip-path">
              {[tooltip.entityName, tooltip.smName, tooltip.cmName]
                .filter(Boolean)
                .join(' → ')}
            </div>
          )}
        </div>
      )}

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
