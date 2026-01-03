import { useState, useEffect, useRef, useCallback, useMemo } from 'react';
import { Entity, TimelineConfig, DEFAULT_TIMELINE_CONFIG } from '../types';
import './TimelineGraph.css';

interface ConfigurableTimelineProps {
  entities: Entity[];
  config?: Partial<TimelineConfig>;
  onConfigChange?: (config: TimelineConfig) => void;
}

interface TimelineData {
  minTime: Date;
  maxTime: Date;
  totalDuration: number;
}

interface TickIntervals {
  major: number;
  minor: number;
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

// Merge partial config with defaults
const mergeConfig = (partial?: Partial<TimelineConfig>): TimelineConfig => {
  if (!partial) return DEFAULT_TIMELINE_CONFIG;
  return {
    display: { ...DEFAULT_TIMELINE_CONFIG.display, ...partial.display },
    features: { ...DEFAULT_TIMELINE_CONFIG.features, ...partial.features },
    filter: { ...DEFAULT_TIMELINE_CONFIG.filter, ...partial.filter },
    zoom: { ...DEFAULT_TIMELINE_CONFIG.zoom, ...partial.zoom },
    highlight: { ...DEFAULT_TIMELINE_CONFIG.highlight, ...partial.highlight },
  };
};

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

const calculateTickIntervals = (durationMs: number): TickIntervals => {
  const durationMinutes = durationMs / 60000;

  if (durationMinutes < 10) {
    return { major: 60000, minor: 15000 };
  } else if (durationMinutes < 30) {
    return { major: 300000, minor: 60000 };
  } else if (durationMinutes < 60) {
    return { major: 600000, minor: 120000 };
  } else {
    return { major: 900000, minor: 300000 };
  }
};

const generateTicks = (
  minTime: Date,
  maxTime: Date,
  intervals: TickIntervals,
  graphWidth: number
): Tick[] => {
  const ticks: Tick[] = [];
  const totalDuration = maxTime.getTime() - minTime.getTime();
  const startMs = Math.floor(minTime.getTime() / intervals.minor) * intervals.minor;

  for (let timeMs = startMs; timeMs <= maxTime.getTime(); timeMs += intervals.minor) {
    if (timeMs < minTime.getTime()) continue;

    const isMajor = timeMs % intervals.major === 0;
    const position = ((timeMs - minTime.getTime()) / totalDuration) * graphWidth;
    const time = new Date(timeMs);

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

const ConfigurableTimeline = ({ entities, config: partialConfig }: ConfigurableTimelineProps) => {
  const config = useMemo(() => mergeConfig(partialConfig), [partialConfig]);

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

  // Apply filters to entities
  const filteredEntities = useMemo(() => {
    let result = entities;

    // Filter by entity IDs
    if (config.filter.entityIds && config.filter.entityIds.length > 0) {
      result = result.filter(e => config.filter.entityIds!.includes(e.id));
    }

    // Filter by entity names
    if (config.filter.entityNames && config.filter.entityNames.length > 0) {
      const namePatterns = config.filter.entityNames.map(n => n.toLowerCase());
      result = result.filter(e =>
        namePatterns.some(pattern => e.name.toLowerCase().includes(pattern))
      );
    }

    // Filter SMs within entities
    if (config.filter.smIds && config.filter.smIds.length > 0) {
      result = result.map(e => ({
        ...e,
        stateMachines: e.stateMachines.filter(sm => config.filter.smIds!.includes(sm.id))
      })).filter(e => e.stateMachines.length > 0);
    }

    // Filter CMs within SMs
    if (config.filter.cmIds && config.filter.cmIds.length > 0) {
      result = result.map(e => ({
        ...e,
        stateMachines: e.stateMachines.map(sm => ({
          ...sm,
          concurrentModes: sm.concurrentModes.filter(cm => config.filter.cmIds!.includes(cm.id))
        }))
      }));
    }

    // Filter by time range
    if (config.filter.timeRange) {
      const rangeStart = new Date(config.filter.timeRange.start).getTime();
      const rangeEnd = new Date(config.filter.timeRange.end).getTime();

      result = result.map(e => ({
        ...e,
        stateMachines: e.stateMachines.filter(sm => {
          const smStart = new Date(sm.startTime).getTime();
          const smEnd = new Date(sm.endTime).getTime();
          return smEnd >= rangeStart && smStart <= rangeEnd;
        })
      })).filter(e => e.stateMachines.length > 0);
    }

    return result;
  }, [entities, config.filter]);

  // Check if an item should be highlighted
  const isHighlighted = useCallback((type: 'entity' | 'sm' | 'cm', id: number) => {
    const { entityIds, smIds, cmIds } = config.highlight;
    const hasHighlights = entityIds.length > 0 || smIds.length > 0 || cmIds.length > 0;

    if (!hasHighlights) return { highlighted: false, dimmed: false };

    switch (type) {
      case 'entity':
        return { highlighted: entityIds.includes(id), dimmed: !entityIds.includes(id) && entityIds.length > 0 };
      case 'sm':
        return { highlighted: smIds.includes(id), dimmed: !smIds.includes(id) && smIds.length > 0 };
      case 'cm':
        return { highlighted: cmIds.includes(id), dimmed: !cmIds.includes(id) && cmIds.length > 0 };
      default:
        return { highlighted: false, dimmed: false };
    }
  }, [config.highlight]);

  const clearMarker = useCallback(() => {
    setMarker({ active: false, time: null, xPosition: 0 });
  }, []);

  useEffect(() => {
    if (!config.features.markerEnabled) return;

    const handleKeyDown = (e: KeyboardEvent) => {
      if (e.key === 'Escape' && marker.active) {
        clearMarker();
      }
    };

    window.addEventListener('keydown', handleKeyDown);
    return () => window.removeEventListener('keydown', handleKeyDown);
  }, [marker.active, clearMarker, config.features.markerEnabled]);

  useEffect(() => {
    if (filteredEntities.length === 0) return;

    let minTime = new Date(8640000000000000);
    let maxTime = new Date(-8640000000000000);

    filteredEntities.forEach((entity) => {
      entity.stateMachines.forEach((sm) => {
        const smStart = new Date(sm.startTime);
        const smEnd = new Date(sm.endTime);
        if (smStart < minTime) minTime = smStart;
        if (smEnd > maxTime) maxTime = smEnd;
      });
    });

    // Apply zoom time range if specified
    if (config.zoom.timeRange) {
      minTime = new Date(config.zoom.timeRange.start);
      maxTime = new Date(config.zoom.timeRange.end);
    }

    const totalDuration = maxTime.getTime() - minTime.getTime();
    setTimelineData({ minTime, maxTime, totalDuration });
  }, [filteredEntities, config.zoom.timeRange]);

  // Layout constants from config
  const ROW_HEIGHT = config.display.entityHeight + config.display.smHeight + 30;
  const SM_HEIGHT = config.display.smHeight;
  const CM_HEIGHT = config.display.cmHeight;
  const LABEL_WIDTH = 100;
  const TIMELINE_START = LABEL_WIDTH + 20;
  const BASE_SVG_WIDTH = 1200;
  const SVG_WIDTH = BASE_SVG_WIDTH * config.zoom.level;
  const GRAPH_WIDTH = SVG_WIDTH - TIMELINE_START - 50;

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
    return date.toISOString().split('T')[1].split('.')[0];
  };

  const getTimeFromX = (x: number): Date | null => {
    if (!timelineData) return null;
    const relativeX = x - TIMELINE_START;
    if (relativeX < 0 || relativeX > GRAPH_WIDTH) return null;
    const ratio = relativeX / GRAPH_WIDTH;
    const timeMs = timelineData.minTime.getTime() + ratio * timelineData.totalDuration;
    return new Date(timeMs);
  };

  const getHitInfo = (x: number, y: number): HitInfo => {
    const result: HitInfo = {};
    const relativeX = x - TIMELINE_START;

    for (let entityIndex = 0; entityIndex < filteredEntities.length; entityIndex++) {
      const entity = filteredEntities[entityIndex];
      const yOffset = 50 + entityIndex * ROW_HEIGHT;

      for (const sm of entity.stateMachines) {
        const smXStart = getXPosition(sm.startTime, GRAPH_WIDTH);
        const smWidth = getWidth(sm.startTime, sm.endTime, GRAPH_WIDTH);
        const smYStart = yOffset;
        const smYEnd = yOffset + SM_HEIGHT;

        if (relativeX >= smXStart && relativeX <= smXStart + smWidth && y >= smYStart && y <= smYEnd) {
          result.entityName = entity.name;
          result.smName = sm.name;
        }

        for (let cmIndex = 0; cmIndex < sm.concurrentModes.length; cmIndex++) {
          const cm = sm.concurrentModes[cmIndex];
          const cmXStart = getXPosition(cm.startTime, GRAPH_WIDTH);
          const cmWidth = getWidth(cm.startTime, cm.endTime, GRAPH_WIDTH);
          const cmYStart = yOffset + SM_HEIGHT + 5 + cmIndex * (CM_HEIGHT + 2);
          const cmYEnd = cmYStart + CM_HEIGHT;

          if (relativeX >= cmXStart && relativeX <= cmXStart + cmWidth && y >= cmYStart && y <= cmYEnd) {
            result.entityName = entity.name;
            result.smName = sm.name;
            result.cmName = cm.name;
          }
        }
      }
    }

    return result;
  };

  const handleMouseMove = (e: React.MouseEvent<SVGSVGElement>) => {
    if (!config.features.tooltipEnabled || !svgRef.current || !timelineData) return;

    const rect = svgRef.current.getBoundingClientRect();
    const x = e.clientX - rect.left;
    const y = e.clientY - rect.top;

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
    const timeStr = time.toISOString().split('T')[1].split('.')[0];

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

  const handleMouseLeave = () => {
    setTooltip((prev) => ({ ...prev, visible: false }));
  };

  const handleDoubleClick = (e: React.MouseEvent<SVGSVGElement>) => {
    if (!config.features.markerEnabled || !svgRef.current || !timelineData) return;

    const rect = svgRef.current.getBoundingClientRect();
    const x = e.clientX - rect.left;

    if (x < TIMELINE_START || x > TIMELINE_START + GRAPH_WIDTH) return;

    const time = getTimeFromX(x);
    if (!time) return;

    setMarker({
      active: true,
      time,
      xPosition: x,
    });
  };

  const handleClick = () => {
    if (config.features.markerEnabled && marker.active) {
      clearMarker();
    }
  };

  if (!timelineData || filteredEntities.length === 0) {
    return <div className="timeline-empty">No timeline data available</div>;
  }

  // Determine tick rendering based on config
  const shouldShowTicks = config.display.showTicks && config.display.tickMode !== 'none';

  return (
    <div className="timeline-graph" ref={containerRef}>
      <div className="timeline-header">
        <div className="timeline-legend">
          <div className="legend-item">
            <div className="legend-color" style={{ backgroundColor: config.display.smColor }}></div>
            <span>SM</span>
          </div>
          <div className="legend-item">
            <div className="legend-color" style={{ backgroundColor: config.display.cmColor }}></div>
            <span>CM</span>
          </div>
        </div>
      </div>

      <div style={{ overflowX: config.zoom.level > 1 ? 'auto' : 'visible' }}>
        <svg
          ref={svgRef}
          className="timeline-svg"
          width={SVG_WIDTH}
          height={filteredEntities.length * ROW_HEIGHT + 100}
          style={{ cursor: marker.active ? 'crosshair' : 'default' }}
          onMouseMove={handleMouseMove}
          onMouseLeave={handleMouseLeave}
          onDoubleClick={handleDoubleClick}
          onClick={handleClick}
        >
          {/* Console-style progress bar patterns */}
          <defs>
            {/* SM striped pattern - uses config.display.smColor */}
            <pattern id="smPatternConfig" patternUnits="userSpaceOnUse" width="8" height="8" patternTransform="rotate(45)">
              <rect width="8" height="8" fill={config.display.smColor} />
              <rect width="4" height="8" fill="#D4922A" />
            </pattern>
            {/* CM striped pattern - uses config.display.cmColor */}
            <pattern id="cmPatternConfig" patternUnits="userSpaceOnUse" width="6" height="6" patternTransform="rotate(45)">
              <rect width="6" height="6" fill={config.display.cmColor} />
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
          {shouldShowTicks && (() => {
            const intervals = calculateTickIntervals(timelineData.totalDuration);
            const ticks = generateTicks(
              timelineData.minTime,
              timelineData.maxTime,
              intervals,
              GRAPH_WIDTH
            );

            return ticks
              .filter(tick => {
                if (config.display.tickMode === 'major') return tick.isMajor;
                if (config.display.tickMode === 'minor') return !tick.isMajor;
                return true;
              })
              .map((tick, index) => (
                <g key={index}>
                  <line
                    x1={TIMELINE_START + tick.position}
                    y1={tick.isMajor ? 18 : 24}
                    x2={TIMELINE_START + tick.position}
                    y2={30}
                    stroke={tick.isMajor ? '#b3b3b3' : '#333333'}
                    strokeWidth={tick.isMajor ? 1.5 : 1}
                    className={tick.isMajor ? 'tick-major' : 'tick-minor'}
                  />
                  {tick.isMajor && tick.label && config.display.showLabels && (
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
          {filteredEntities.map((entity, entityIndex) => {
            const yOffset = 50 + entityIndex * ROW_HEIGHT;
            const entityHighlight = isHighlighted('entity', entity.id);

            return (
              <g
                key={entity.id}
                style={{ opacity: entityHighlight.dimmed ? config.highlight.dimOpacity : 1 }}
              >
                {/* Entity label - console style */}
                {config.display.showLabels && (
                  <text
                    x="10"
                    y={yOffset + SM_HEIGHT / 2}
                    fontSize="13"
                    fontFamily="monospace"
                    fontWeight="bold"
                    fill={entityHighlight.highlighted ? config.highlight.highlightColor : '#F5A623'}
                    dominantBaseline="middle"
                  >
                    {entity.name}
                  </text>
                )}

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
                  const smHighlight = isHighlighted('sm', sm.id);

                  return (
                    <g
                      key={sm.id}
                      style={{ opacity: smHighlight.dimmed ? config.highlight.dimOpacity : 1 }}
                    >
                      {/* SM rectangle - console progress bar style */}
                      <rect
                        x={xStart}
                        y={yOffset}
                        width={width}
                        height={SM_HEIGHT}
                        fill={smHighlight.highlighted ? config.highlight.highlightColor : 'url(#smPatternConfig)'}
                        stroke={smHighlight.highlighted ? '#000' : '#FFB83D'}
                        strokeWidth={smHighlight.highlighted ? 3 : 2}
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
                      {config.display.showLabels && (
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
                      )}

                      {/* Concurrent Modes */}
                      {sm.concurrentModes.map((cm, cmIndex) => {
                        const cmXStart = TIMELINE_START + getXPosition(cm.startTime, GRAPH_WIDTH);
                        const cmWidth = getWidth(cm.startTime, cm.endTime, GRAPH_WIDTH);
                        const cmYOffset = yOffset + SM_HEIGHT + 5 + cmIndex * (CM_HEIGHT + 2);
                        const cmHighlight = isHighlighted('cm', cm.id);

                        return (
                          <g
                            key={cm.id}
                            style={{ opacity: cmHighlight.dimmed ? config.highlight.dimOpacity : 1 }}
                          >
                            {/* CM rectangle - console progress bar style */}
                            <rect
                              x={cmXStart}
                              y={cmYOffset}
                              width={cmWidth}
                              height={CM_HEIGHT}
                              fill={cmHighlight.highlighted ? config.highlight.highlightColor : 'url(#cmPatternConfig)'}
                              stroke={cmHighlight.highlighted ? '#000' : '#D4962A'}
                              strokeWidth={cmHighlight.highlighted ? 2 : 1.5}
                              className="cm-rect"
                            />

                            {config.display.showLabels && (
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
                            )}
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
          {config.features.markerEnabled && marker.active && (
            <line
              x1={marker.xPosition}
              y1={30}
              x2={marker.xPosition}
              y2={filteredEntities.length * ROW_HEIGHT + 50}
              stroke="#FF6B6B"
              strokeWidth="2"
              strokeDasharray="6,3"
              className="marker-line"
            />
          )}
        </svg>
      </div>

      {/* Tooltip */}
      {config.features.tooltipEnabled && tooltip.visible && (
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
          <strong>Showing Entities:</strong> {filteredEntities.length}
        </p>
        <p>
          <strong>Total SMs:</strong>{' '}
          {filteredEntities.reduce((sum, e) => sum + e.stateMachines.length, 0)}
        </p>
        <p>
          <strong>Total CMs:</strong>{' '}
          {filteredEntities.reduce(
            (sum, e) =>
              sum + e.stateMachines.reduce((s, sm) => s + sm.concurrentModes.length, 0),
            0
          )}
        </p>
      </div>
    </div>
  );
};

export default ConfigurableTimeline;
