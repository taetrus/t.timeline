import { useState, useEffect, useLayoutEffect, useRef, useCallback, useMemo } from 'react';
import { EM, TimelineConfig, DEFAULT_TIMELINE_CONFIG } from '../types';
import './TimelineGraph.css';

interface ConfigurableTimelineProps {
  ems: EM[];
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
  emName?: string;
  smName?: string;
  cmName?: string;
}

interface HitInfo {
  emName?: string;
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

// Get effective end time - use current time if endTime is null (in-progress item)
const getEffectiveEndTime = (endTime: string | null | undefined): string => {
  if (endTime) return endTime;
  return new Date().toISOString();
};

// Check if an item is in-progress (no endTime yet)
const isInProgress = (endTime: string | null | undefined): boolean => {
  return !endTime;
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
      label = time.toLocaleTimeString([], {
        hour: '2-digit',
        minute: '2-digit',
        hour12: false
      });
    }

    ticks.push({ time, position, isMajor, label });
  }

  return ticks;
};

const ConfigurableTimeline = ({ ems, config: partialConfig }: ConfigurableTimelineProps) => {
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
  const [containerWidth, setContainerWidth] = useState<number>(800);
  const svgRef = useRef<SVGSVGElement>(null);
  const containerRef = useRef<HTMLDivElement>(null);

  // Measure container width synchronously before paint
  useLayoutEffect(() => {
    const updateWidth = () => {
      if (containerRef.current) {
        const width = containerRef.current.clientWidth;
        if (width > 0) {
          setContainerWidth(width);
        }
      }
    };

    updateWidth();

    // Also observe container size changes
    const resizeObserver = new ResizeObserver(() => {
      requestAnimationFrame(updateWidth);
    });
    if (containerRef.current) {
      resizeObserver.observe(containerRef.current);
    }

    window.addEventListener('resize', updateWidth);

    return () => {
      window.removeEventListener('resize', updateWidth);
      resizeObserver.disconnect();
    };
  }, []);

  // Apply filters to EMs
  const filteredEMs = useMemo(() => {
    let result = ems;

    // Filter by EM IDs
    if (config.filter.emIds && config.filter.emIds.length > 0) {
      result = result.filter(e => config.filter.emIds!.includes(e.id));
    }

    // Filter by EM names (exact match, case-insensitive)
    if (config.filter.emNames && config.filter.emNames.length > 0) {
      const namePatterns = config.filter.emNames.map(n => n.toLowerCase());
      result = result.filter(e =>
        namePatterns.some(pattern => e.name.toLowerCase() === pattern)
      );
    }

    // Filter SMs within EMs
    if (config.filter.smIds && config.filter.smIds.length > 0) {
      result = result.map(e => ({
        ...e,
        sms: e.sms.filter(sm => config.filter.smIds!.includes(sm.id))
      })).filter(e => e.sms.length > 0);
    }

    // Filter CMs within SMs
    if (config.filter.cmIds && config.filter.cmIds.length > 0) {
      result = result.map(e => ({
        ...e,
        sms: e.sms.map(sm => ({
          ...sm,
          cms: sm.cms.filter(cm => config.filter.cmIds!.includes(cm.id))
        }))
      }));
    }

    // Filter by time range
    if (config.filter.timeRange) {
      const rangeStart = new Date(config.filter.timeRange.start).getTime();
      const rangeEnd = new Date(config.filter.timeRange.end).getTime();

      result = result.map(e => ({
        ...e,
        sms: e.sms.filter(sm => {
          const smStart = new Date(sm.startTime).getTime();
          const smEnd = new Date(getEffectiveEndTime(sm.endTime)).getTime();
          return smEnd >= rangeStart && smStart <= rangeEnd;
        })
      })).filter(e => e.sms.length > 0);
    }

    return result;
  }, [ems, config.filter]);

  // Check if an item should be highlighted
  const isHighlighted = useCallback((type: 'em' | 'sm' | 'cm', id: number) => {
    const { emIds, smIds, cmIds } = config.highlight;
    const hasHighlights = emIds.length > 0 || smIds.length > 0 || cmIds.length > 0;

    if (!hasHighlights) return { highlighted: false, dimmed: false };

    switch (type) {
      case 'em':
        return { highlighted: emIds.includes(id), dimmed: !emIds.includes(id) && emIds.length > 0 };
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
    if (filteredEMs.length === 0) return;

    let minTime = new Date(8640000000000000);
    let maxTime = new Date(-8640000000000000);

    filteredEMs.forEach((em) => {
      em.sms.forEach((sm) => {
        const smStart = new Date(sm.startTime);
        const smEnd = new Date(getEffectiveEndTime(sm.endTime));
        if (smStart < minTime) minTime = smStart;
        if (smEnd > maxTime) maxTime = smEnd;

        // Also check CMs which may extend beyond SM
        sm.cms.forEach((cm) => {
          const cmEnd = new Date(getEffectiveEndTime(cm.endTime));
          if (cmEnd > maxTime) maxTime = cmEnd;
        });
      });
    });

    // Apply zoom time range if specified
    if (config.zoom.timeRange) {
      minTime = new Date(config.zoom.timeRange.start);
      maxTime = new Date(config.zoom.timeRange.end);
    }

    const totalDuration = maxTime.getTime() - minTime.getTime();
    setTimelineData({ minTime, maxTime, totalDuration });
  }, [filteredEMs, config.zoom.timeRange]);

  // Layout constants from config
  const ROW_HEIGHT = config.display.emHeight + config.display.smHeight + 30;
  const SM_HEIGHT = config.display.smHeight;
  const CM_HEIGHT = config.display.cmHeight;
  const LABEL_WIDTH = 100;
  const TIMELINE_START = LABEL_WIDTH + 20;
  // Use container width, with minimum of 600px for readability
  // If containerWidth is 0 (not yet measured), use 100% via CSS
  const effectiveContainerWidth = containerWidth > 0 ? containerWidth : 800;
  const BASE_SVG_WIDTH = Math.max(effectiveContainerWidth - 10, 600);
  const SVG_WIDTH = BASE_SVG_WIDTH * config.zoom.level;
  const GRAPH_WIDTH = SVG_WIDTH - TIMELINE_START - 30;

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
    return date.toLocaleTimeString([], {
      hour: '2-digit',
      minute: '2-digit',
      second: '2-digit',
      hour12: false
    });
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

    for (let emIndex = 0; emIndex < filteredEMs.length; emIndex++) {
      const em = filteredEMs[emIndex];
      const yOffset = 50 + emIndex * ROW_HEIGHT;

      for (const sm of em.sms) {
        const smXStart = getXPosition(sm.startTime, GRAPH_WIDTH);
        const smWidth = getWidth(sm.startTime, getEffectiveEndTime(sm.endTime), GRAPH_WIDTH);
        const smYStart = yOffset;
        const smYEnd = yOffset + SM_HEIGHT;

        if (relativeX >= smXStart && relativeX <= smXStart + smWidth && y >= smYStart && y <= smYEnd) {
          result.emName = em.name;
          result.smName = sm.name;
        }

        for (let cmIndex = 0; cmIndex < sm.cms.length; cmIndex++) {
          const cm = sm.cms[cmIndex];
          const cmXStart = getXPosition(cm.startTime, GRAPH_WIDTH);
          const cmWidth = getWidth(cm.startTime, getEffectiveEndTime(cm.endTime), GRAPH_WIDTH);
          const cmYStart = yOffset + SM_HEIGHT + 5 + cmIndex * (CM_HEIGHT + 2);
          const cmYEnd = cmYStart + CM_HEIGHT;

          if (relativeX >= cmXStart && relativeX <= cmXStart + cmWidth && y >= cmYStart && y <= cmYEnd) {
            result.emName = em.name;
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
    const timeStr = time.toLocaleTimeString([], {
      hour: '2-digit',
      minute: '2-digit',
      second: '2-digit',
      hour12: false
    });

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

  if (!timelineData || filteredEMs.length === 0) {
    return <div className="timeline-empty">No timeline data available</div>;
  }

  // Determine tick rendering based on config
  const shouldShowTicks = config.display.showTicks && config.display.tickMode !== 'none';

  return (
    <div className="timeline-graph" ref={containerRef}>
      <div style={{ overflowX: config.zoom.level > 1 ? 'auto' : 'visible', width: '100%' }}>
        <svg
          ref={svgRef}
          className="timeline-svg"
          width="100%"
          height={filteredEMs.length * ROW_HEIGHT + 100}
          style={{
            cursor: marker.active ? 'crosshair' : 'default',
            display: 'block'
          }}
          viewBox={`0 0 ${SVG_WIDTH} ${filteredEMs.length * ROW_HEIGHT + 100}`}
          preserveAspectRatio="xMinYMin slice"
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

          {/* Render each EM */}
          {filteredEMs.map((em, emIndex) => {
            const yOffset = 50 + emIndex * ROW_HEIGHT;
            const emHighlight = isHighlighted('em', em.id);

            return (
              <g
                key={em.id}
                style={{ opacity: emHighlight.dimmed ? config.highlight.dimOpacity : 1 }}
              >
                {/* EM label - console style */}
                {config.display.showLabels && (
                  <text
                    x="10"
                    y={yOffset + SM_HEIGHT / 2}
                    fontSize="13"
                    fontFamily="monospace"
                    fontWeight="bold"
                    fill={emHighlight.highlighted ? config.highlight.highlightColor : '#F5A623'}
                    dominantBaseline="middle"
                  >
                    {em.name}
                  </text>
                )}

                {/* EM baseline */}
                <line
                  x1={TIMELINE_START}
                  y1={yOffset + SM_HEIGHT / 2}
                  x2={TIMELINE_START + GRAPH_WIDTH}
                  y2={yOffset + SM_HEIGHT / 2}
                  stroke="#333333"
                  strokeWidth="1"
                  strokeDasharray="4"
                />

                {/* SMs */}
                {em.sms.map((sm) => {
                  const xStart = TIMELINE_START + getXPosition(sm.startTime, GRAPH_WIDTH);
                  const effectiveEndTime = getEffectiveEndTime(sm.endTime);
                  const width = getWidth(sm.startTime, effectiveEndTime, GRAPH_WIDTH);
                  const smHighlight = isHighlighted('sm', sm.id);
                  const smInProgress = isInProgress(sm.endTime);

                  return (
                    <g
                      key={sm.id}
                      style={{ opacity: smHighlight.dimmed ? config.highlight.dimOpacity : 1 }}
                      className={smInProgress ? 'in-progress' : ''}
                    >
                      {/* SM rectangle - console progress bar style */}
                      <rect
                        x={xStart}
                        y={yOffset}
                        width={width}
                        height={SM_HEIGHT}
                        fill={smHighlight.highlighted ? config.highlight.highlightColor : 'url(#smPatternConfig)'}
                        stroke={smInProgress ? '#4ade80' : (smHighlight.highlighted ? '#000' : '#FFB83D')}
                        strokeWidth={smHighlight.highlighted ? 3 : 2}
                        className={`sm-rect ${smInProgress ? 'sm-in-progress' : ''}`}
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

                      {/* CMs */}
                      {sm.cms.map((cm, cmIndex) => {
                        const cmXStart = TIMELINE_START + getXPosition(cm.startTime, GRAPH_WIDTH);
                        const cmEffectiveEndTime = getEffectiveEndTime(cm.endTime);
                        const cmWidth = getWidth(cm.startTime, cmEffectiveEndTime, GRAPH_WIDTH);
                        const cmYOffset = yOffset + SM_HEIGHT + 5 + cmIndex * (CM_HEIGHT + 2);
                        const cmHighlight = isHighlighted('cm', cm.id);
                        const cmInProgress = isInProgress(cm.endTime);

                        return (
                          <g
                            key={cm.id}
                            style={{ opacity: cmHighlight.dimmed ? config.highlight.dimOpacity : 1 }}
                            className={cmInProgress ? 'in-progress' : ''}
                          >
                            {/* CM rectangle - console progress bar style */}
                            <rect
                              x={cmXStart}
                              y={cmYOffset}
                              width={cmWidth}
                              height={CM_HEIGHT}
                              fill={cmHighlight.highlighted ? config.highlight.highlightColor : 'url(#cmPatternConfig)'}
                              stroke={cmInProgress ? '#4ade80' : (cmHighlight.highlighted ? '#000' : '#D4962A')}
                              strokeWidth={cmHighlight.highlighted ? 2 : 1.5}
                              className={`cm-rect ${cmInProgress ? 'cm-in-progress' : ''}`}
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
              y2={filteredEMs.length * ROW_HEIGHT + 50}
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
          {(tooltip.emName || tooltip.smName || tooltip.cmName) && (
            <div className="tooltip-path">
              {[tooltip.emName, tooltip.smName, tooltip.cmName]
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
          <strong>Showing EMs:</strong> {filteredEMs.length}
        </p>
        <p>
          <strong>Total SMs:</strong>{' '}
          {filteredEMs.reduce((sum, e) => sum + e.sms.length, 0)}
        </p>
        <p>
          <strong>Total CMs:</strong>{' '}
          {filteredEMs.reduce(
            (sum, e) =>
              sum + e.sms.reduce((s, sm) => s + sm.cms.length, 0),
            0
          )}
        </p>
      </div>
    </div>
  );
};

export default ConfigurableTimeline;
