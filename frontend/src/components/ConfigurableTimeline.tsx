import { memo, useState, useEffect, useLayoutEffect, useRef, useCallback, useMemo } from 'react';
import { EM, SM, CM, TimelineConfig, DEFAULT_TIMELINE_CONFIG, Selection } from '../types';
import {
  endMs,
  startMs,
  phaseOf,
  emPhase,
  Phase,
  formatClock,
  formatClockShort,
  formatDelta,
  formatDuration,
} from '../timeFormat';
import { useNow } from '../hooks/useNow';
import './ConfigurableTimeline.css';

interface ConfigurableTimelineProps {
  ems: EM[];
  config?: Partial<TimelineConfig>;
  selection: Selection;
  onSelect: (selection: Selection) => void;
}

interface Tick {
  ms: number;
  x: number;
  isMajor: boolean;
}

/** Tooltip state. `pinned`: opened by a tap, stays until dismissed (touch has no hover). */
interface PointerInfo {
  x: number;
  y: number;
  ms: number;
  path: string | null;
  pinned: boolean;
}

/** How much time the view shows. Windows follow "now"; "all" fits every item. */
type WindowKey = '1m' | '5m' | '15m' | '1h' | 'all';
const WINDOWS: { key: WindowKey; label: string; ms: number }[] = [
  { key: '1m', label: '1m', ms: 60_000 },
  { key: '5m', label: '5m', ms: 300_000 },
  { key: '15m', label: '15m', ms: 900_000 },
  { key: '1h', label: '1h', ms: 3_600_000 },
  { key: 'all', label: 'All', ms: Infinity },
];

// Layout
const LABEL_W = 132;
const RIGHT_PAD = 28;
const AXIS_H = 34;
const MIN_WIDTH = 320;
// Rows drawn above and below the scroll viewport. Rows further away are not drawn at all.
const OVERSCAN_ROWS = 10;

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

// Major/minor tick pairs, finest first. A label needs ~84px, so the pick depends on width too.
const TICK_STEPS: { major: number; minor: number }[] = [
  { major: 5000, minor: 1000 },
  { major: 15000, minor: 5000 },
  { major: 30000, minor: 10000 },
  { major: 60000, minor: 15000 },
  { major: 300000, minor: 60000 },
  { major: 600000, minor: 120000 },
  { major: 1800000, minor: 600000 },
  { major: 3600000, minor: 900000 },
  { major: 10800000, minor: 3600000 },
];
const LABEL_SPACE = 84;

const tickIntervals = (durationMs: number, widthPx: number) => {
  const msPerPx = durationMs / Math.max(widthPx, 1);
  return TICK_STEPS.find((t) => t.major / msPerPx >= LABEL_SPACE) ?? TICK_STEPS[TICK_STEPS.length - 1];
};

const emBounds = (em: EM, now: number) => {
  let start = startMs(em.startTime);
  let end = -Infinity;
  for (const sm of em.sms) {
    const s = startMs(sm.startTime);
    if (Number.isNaN(start) || s < start) start = s;
    end = Math.max(end, endMs(sm.endTime, now));
    for (const cm of sm.cms) end = Math.max(end, endMs(cm.endTime, now));
  }
  // No SMs yet (EM_CREATED arrives before the first SM_CREATED): the EM's own times
  if (em.sms.length === 0) end = endMs(em.endTime, now);
  return { start, end };
};


interface RowGeometry {
  rowH: number;
  padT: number;
  smH: number;
  cmH: number;
  svgWidth: number;
  domainMin: number;
  span: number;
  showLabels: boolean;
}

interface EMRowProps {
  em: EM;
  index: number;
  phase: Phase;
  now: number;
  x: (ms: number) => number;
  geo: RowGeometry;
  highlightCfg: TimelineConfig['highlight'];
  customColors: Partial<TimelineConfig['display']>;
  selection: Selection;
  rowSelected: boolean;
  rovingKey: string | null;
  onSelect: (selection: Selection) => void;
  onNavFocus: (key: string) => void;
}

const activate = (e: React.KeyboardEvent, next: Selection, onSelect: (s: Selection) => void) => {
  if (e.key === 'Enter' || e.key === ' ') {
    e.preventDefault();
    onSelect(next);
  }
};

/**
 * One EM row: name, service line, SM bars and CM lines. Memoized: a completed row does not
 * change as time passes, so it skips the once-a-second redraw (see sameRow).
 */
const EMRowView = ({
  em,
  index: i,
  phase,
  now,
  x,
  geo,
  highlightCfg,
  customColors,
  selection,
  rowSelected,
  rovingKey,
  onSelect,
  onNavFocus,
}: EMRowProps) => {
  const { rowH, padT, smH, cmH, svgWidth, domainMin, span, showLabels } = geo;
  const rowTop = i * rowH;

  const highlight = (kind: 'em' | 'sm' | 'cm', id: number) => {
    const { emIds, smIds, cmIds } = highlightCfg;
    const list = kind === 'em' ? emIds : kind === 'sm' ? smIds : cmIds;
    return { on: list.includes(id), dim: list.length > 0 && !list.includes(id) };
  };
  const isSelected = (kind: 'em' | 'sm' | 'cm', id: number) => selection?.kind === kind && selection.id === id;
  const nav = (key: string) => ({
    'data-nav': key,
    'data-row': i,
    tabIndex: key === rovingKey ? 0 : -1,
    onFocus: () => onNavFocus(key),
  });

  /**
   * One interval bar. Running: solid to now, outline to the planned end.
   * Scheduled: outline only. Completed: solid.
   */
  const renderBar = (s: number, e: number, y: number, h: number, barPhase: Phase, doneFill: string, hl: { on: boolean }) => {
    const x0 = x(s);
    const x1 = Math.max(x(e), x0 + 2);
    const stroke = hl.on ? highlightCfg.highlightColor : undefined;
    if (barPhase === 'done') {
      return <rect className="tl-bar" x={x0} y={y} width={x1 - x0} height={h} fill={doneFill} stroke={stroke} strokeWidth={hl.on ? 2 : undefined} />;
    }
    if (barPhase === 'scheduled') {
      return <rect className="tl-bar is-scheduled" x={x0 + 0.75} y={y + 0.75} width={Math.max(x1 - x0 - 1.5, 1)} height={h - 1.5} stroke={stroke} />;
    }
    const xn = Math.min(Math.max(x(now), x0), x1);
    return (
      <>
        <rect className="tl-bar is-remaining" x={x0 + 0.75} y={y + 0.75} width={Math.max(x1 - x0 - 1.5, 1)} height={h - 1.5} stroke={stroke} />
        <rect className="tl-bar is-running" x={x0} y={y} width={Math.max(xn - x0, 2)} height={h} />
      </>
    );
  };

  const renderCM = (sm: SM, cm: CM, lane: number) => {
    const y = rowTop + padT + smH + 4 + lane * (cmH + 3);
    const s = startMs(cm.startTime);
    const e = endMs(cm.endTime, now);
    const smEnd = endMs(sm.endTime, now);
    const cmPhase = phaseOf(cm.startTime, cm.endTime, now);
    const h = highlight('cm', cm.id);
    const doneFill = customColors.cmColor ?? 'var(--done-cm)';
    const insideEnd = Math.min(e, smEnd);
    return (
      <g
        key={cm.id}
        className={`tl-item tl-cm is-${cmPhase}${isSelected('cm', cm.id) ? ' is-selected' : ''}`}
        style={{ opacity: h.dim ? highlightCfg.dimOpacity : 1 }}
        role="button"
        {...nav(`cm-${cm.id}`)}
        data-path={`${em.name} › ${sm.name} › ${cm.name}`}
        aria-label={`${cm.name}, ${em.name} / ${sm.name}, ${cmPhase}, ${formatClock(s)} to ${formatClock(e)}`}
        onClick={() => onSelect({ kind: 'cm', id: cm.id })}
        onKeyDown={(ev) => activate(ev, { kind: 'cm', id: cm.id }, onSelect)}
      >
        <rect className="tl-hit" x={x(s)} y={y - 2} width={Math.max(x(e) - x(s), 4)} height={cmH + 4} />
        {renderBar(s, insideEnd, y, cmH, cmPhase, doneFill, h)}
        {e > smEnd && (
          <line className="tl-cm-overrun" x1={x(smEnd)} x2={x(e)} y1={y + cmH / 2} y2={y + cmH / 2} strokeWidth={cmH} />
        )}
      </g>
    );
  };

  const emH = highlight('em', em.id);
  const b = emBounds(em, now);
  const rowClass =
    (rowSelected ? ' is-selected' : phase === 'running' ? ' is-running' : '') + (emH.on ? ' is-highlighted' : '');
  const barY = rowTop + padT;
  const meta =
    phase === 'running'
      ? `running · ${formatDuration(now - b.start)}`
      : phase === 'scheduled'
        ? `due ${formatClock(b.start)}`
        : span < 10 * 60000
          ? `${formatClock(b.start)}–${formatClock(b.end)}`
          : `${formatClockShort(b.start)}–${formatClockShort(b.end)}`;
  return (
    <g style={{ opacity: emH.dim ? highlightCfg.dimOpacity : 1 }}>
      <rect className={`tl-row${rowClass}`} x={0.5} y={rowTop + 0.5} width={svgWidth - 1} height={rowH - 1} />

      <g
        className={`tl-em${isSelected('em', em.id) ? ' is-selected' : ''}`}
        role="button"
        {...nav(`em-${em.id}`)}
        aria-label={`${em.name}, ${phase}`}
        onClick={() => onSelect({ kind: 'em', id: em.id })}
        onKeyDown={(e) => activate(e, { kind: 'em', id: em.id }, onSelect)}
      >
        <rect className="tl-hit tl-em-hit" x={0} y={rowTop} width={LABEL_W - 8} height={rowH} />
        <text
          className="tl-em-name"
          x={20}
          y={barY + smH / 2}
          fill={emH.on ? highlightCfg.highlightColor : customColors.emColor ?? 'var(--ink)'}
          textDecoration={emH.on ? 'underline' : undefined}
        >
          {em.name}
        </text>
        <text className={`tl-em-meta is-${phase}`} x={20} y={barY + smH + 15}>
          {meta}
        </text>
      </g>

      {em.sms.length > 0 && (
        <line className="tl-service" x1={x(b.start)} x2={x(b.end)} y1={barY + smH / 2} y2={barY + smH / 2} />
      )}

      {em.sms.map((sm, smIndex) => {
        const s = startMs(sm.startTime);
        const e = endMs(sm.endTime, now);
        const smPhase = phaseOf(sm.startTime, sm.endTime, now);
        const h = highlight('sm', sm.id);
        const x0 = x(s);
        const w = x(e) - x0;
        const y = barY;
        const x1 = Math.max(x(e), x0 + 2);
        const xn = Math.min(Math.max(x(now), x0), x1);
        // A label shows only if it fits its bar (13px semi-condensed, about 7px a character)
        const labelFits = showLabels && w >= sm.name.length * 7 + 12;
        return (
          <g key={sm.id} style={{ opacity: h.dim ? highlightCfg.dimOpacity : 1 }}>
            <g
              className={`tl-item tl-sm is-${smPhase}${isSelected('sm', sm.id) ? ' is-selected' : ''}`}
              role="button"
              {...nav(`sm-${sm.id}`)}
                data-path={`${em.name} › ${sm.name}`}
              aria-label={`${sm.name}, ${em.name}, ${smPhase}, ${formatClock(s)} to ${formatClock(e)}`}
              onClick={() => onSelect({ kind: 'sm', id: sm.id })}
              onKeyDown={(ev) => activate(ev, { kind: 'sm', id: sm.id }, onSelect)}
            >
              <rect className="tl-hit" x={x0} y={y - 4} width={Math.max(w, 4)} height={smH + 8} />
              {renderBar(s, e, y, smH, smPhase, customColors.smColor ?? 'var(--done)', h)}
              {/* Platform tick where the SM starts */}
              {s >= domainMin && <line className="tl-sm-tick" x1={x0} x2={x0} y1={y - 5} y2={y + smH + 5} />}
              {labelFits && (
                <>
                  {/* Clip every label to its bar; a running label is dark on the solid part, yellow over the outline */}
                  <clipPath id={`tl-clip-${sm.id}`}>
                    <rect x={x0} y={y} width={x1 - x0} height={smH} />
                  </clipPath>
                  <text className="tl-sm-label" x={x0 + 7} y={y + smH / 2} clipPath={`url(#tl-clip-${sm.id})`}>
                    {sm.name}
                  </text>
                  {smPhase === 'running' && (
                    <>
                      <clipPath id={`tl-clip-run-${sm.id}`}>
                        <rect x={x0} y={y} width={Math.max(xn - x0, 0)} height={smH} />
                      </clipPath>
                      <text
                        className="tl-sm-label is-on-signal"
                        x={x0 + 7}
                        y={y + smH / 2}
                        clipPath={`url(#tl-clip-run-${sm.id})`}
                        aria-hidden="true"
                      >
                        {sm.name}
                      </text>
                    </>
                  )}
                </>
              )}
            </g>
            {/* Alternate CM lanes so a CM running past its SM never collides with the next SM's CM */}
            {sm.cms.map((cm) => renderCM(sm, cm, smIndex % 2))}
          </g>
        );
      })}
    </g>
  );
};

/** Props equal, ignoring `now` while the row stays completed: its output cannot change. */
const sameRow = (a: EMRowProps, b: EMRowProps) => {
  for (const key of Object.keys(a) as (keyof EMRowProps)[]) {
    if (key === 'now' && a.phase === 'done' && b.phase === 'done') continue;
    if (a[key] !== b[key]) return false;
  }
  return true;
};

const EMRow = memo(EMRowView, sameRow);

const ConfigurableTimeline = ({ ems, config: partialConfig, selection, onSelect }: ConfigurableTimelineProps) => {
  const config = useMemo(() => mergeConfig(partialConfig), [partialConfig]);
  // Colors the AI set explicitly override the world palette
  const customColors = useMemo<Partial<TimelineConfig['display']>>(() => partialConfig?.display ?? {}, [partialConfig]);
  const now = useNow(1000);

  const [containerWidth, setContainerWidth] = useState(900);
  // Visible part of the scroll container, for drawing only the rows on screen
  const [viewport, setViewport] = useState({ top: 0, height: 900 });
  const [pointer, setPointer] = useState<PointerInfo | null>(null);
  const [markerMs, setMarkerMs] = useState<number | null>(null);
  const [windowChoice, setWindowChoice] = useState<WindowKey | null>(null);
  // Roving tab stop: the graph is one Tab stop; arrow keys move between EMs, SMs and CMs
  const [focusKey, setFocusKey] = useState<string | null>(null);
  const scrollRef = useRef<HTMLDivElement>(null);
  const tooltipRef = useRef<HTMLDivElement>(null);

  // Measure the scroll container before paint, and on every resize
  useLayoutEffect(() => {
    const el = scrollRef.current;
    if (!el) return;
    const update = () => {
      if (el.clientWidth > 0) setContainerWidth(el.clientWidth);
      setViewport((v) => (v.height === el.clientHeight ? v : { ...v, height: el.clientHeight }));
    };
    update();
    const observer = new ResizeObserver(() => requestAnimationFrame(update));
    observer.observe(el);
    return () => observer.disconnect();
  }, []);

  // Keep the tooltip on screen: flip it to the left of the pointer when it would cross the right edge
  useLayoutEffect(() => {
    const el = tooltipRef.current;
    if (!el || !pointer) return;
    const w = el.offsetWidth;
    const left = pointer.x + 14 + w > window.innerWidth - 8 ? Math.max(pointer.x - 14 - w, 8) : pointer.x + 14;
    el.style.left = `${left}px`;
  }, [pointer]);

  // Esc clears the double-click marker
  useEffect(() => {
    if (!config.features.markerEnabled || markerMs === null) return;
    const onKey = (e: KeyboardEvent) => {
      if (e.key === 'Escape') setMarkerMs(null);
    };
    window.addEventListener('keydown', onKey);
    return () => window.removeEventListener('keydown', onKey);
  }, [markerMs, config.features.markerEnabled]);

  // Totals across all data, not just this view
  const totals = useMemo(
    () => ({
      em: ems.length,
      sm: ems.reduce((n, e) => n + e.sms.length, 0),
      cm: ems.reduce((n, e) => n + e.sms.reduce((m, sm) => m + sm.cms.length, 0), 0),
    }),
    [ems]
  );

  // Apply the AI filter config
  const filteredEMs = useMemo(() => {
    const { emIds, emNames, smIds, cmIds, timeRange } = config.filter;
    let result = ems;
    if (emIds && emIds.length > 0) result = result.filter((e) => emIds.includes(e.id));
    if (emNames && emNames.length > 0) {
      const names = emNames.map((n) => n.toLowerCase());
      result = result.filter((e) => names.includes(e.name.toLowerCase()));
    }
    if (smIds && smIds.length > 0) {
      result = result
        .map((e) => ({ ...e, sms: e.sms.filter((sm) => smIds.includes(sm.id)) }))
        .filter((e) => e.sms.length > 0);
    }
    if (cmIds && cmIds.length > 0) {
      result = result.map((e) => ({
        ...e,
        sms: e.sms.map((sm) => ({ ...sm, cms: sm.cms.filter((cm) => cmIds.includes(cm.id)) })),
      }));
    }
    if (timeRange) {
      const from = new Date(timeRange.start).getTime();
      const to = new Date(timeRange.end).getTime();
      result = result
        .map((e) => ({
          ...e,
          sms: e.sms.filter((sm) => endMs(sm.endTime, Date.now()) >= from && startMs(sm.startTime) <= to),
        }))
        .filter((e) => e.sms.length > 0);
    }
    return result.filter((e) => e.sms.length > 0 || !Number.isNaN(startMs(e.startTime)));
  }, [ems, config.filter]);

  // When the assistant points at items (highlight or filter), show all of time so they are on screen
  const { emIds: hlEm, smIds: hlSm, cmIds: hlCm } = config.highlight;
  const f = config.filter;
  const hasFilter = !!(f.emIds?.length || f.emNames?.length || f.smIds?.length || f.cmIds?.length || f.timeRange);
  const aiFocus = hlEm.length + hlSm.length + hlCm.length > 0 || hasFilter;
  useEffect(() => {
    if (aiFocus) setWindowChoice(null);
  }, [partialConfig, aiFocus]);

  // Time span of the highlighted items, so the view can fit them instead of all of time
  const hlBounds = useMemo(() => {
    let min = Infinity;
    let max = -Infinity;
    const take = (st: string, en: string | null) => {
      min = Math.min(min, startMs(st));
      max = Math.max(max, endMs(en, now));
    };
    for (const em of filteredEMs) {
      for (const sm of em.sms) {
        if (hlEm.includes(em.id) || hlSm.includes(sm.id)) take(sm.startTime, sm.endTime);
        for (const cm of sm.cms) {
          if (hlEm.includes(em.id) || hlCm.includes(cm.id)) take(cm.startTime, cm.endTime);
        }
      }
    }
    return Number.isFinite(min) && Number.isFinite(max) ? { min, max } : null;
  }, [filteredEMs, hlEm, hlSm, hlCm, now]);

  const anyLive = filteredEMs.some((em) => emPhase(em, now) !== 'done' && em.sms.length > 0);
  // Until the operator picks, follow the last minute while anything runs, else fit everything
  const activeWindow: WindowKey = windowChoice ?? (aiFocus || !anyLive ? 'all' : '1m');
  const aiRange = config.zoom.timeRange;
  // A fresh AI highlight fits the view to its items until the operator picks a window
  const fitHighlight = !aiRange && windowChoice === null && hlBounds !== null;

  // Time domain. Keep the previous object while min and max are unchanged, so x() and the
  // memoized rows stay stable between clock ticks.
  const domainRef = useRef<{ min: number; max: number } | null>(null);
  const domain = useMemo(() => {
    const next = computeDomain();
    const prev = domainRef.current;
    if (next && prev && next.min === prev.min && next.max === prev.max) return prev;
    domainRef.current = next;
    return next;
  }, [filteredEMs, aiRange, activeWindow, now, anyLive, fitHighlight, hlBounds]);

  function computeDomain() {
    if (aiRange) {
      return { min: new Date(aiRange.start).getTime(), max: new Date(aiRange.end).getTime() };
    }
    if (fitHighlight && hlBounds) {
      const pad = Math.max((hlBounds.max - hlBounds.min) * 0.15, 10_000);
      return { min: hlBounds.min - pad, max: hlBounds.max + pad };
    }
    const win = WINDOWS.find((w) => w.key === activeWindow)!;
    let min = Infinity;
    let max = -Infinity;
    for (const em of filteredEMs) {
      const b = emBounds(em, now);
      if (!Number.isNaN(b.start)) min = Math.min(min, b.start);
      if (Number.isFinite(b.end)) max = Math.max(max, b.end);
    }
    if (!Number.isFinite(min)) return null;
    if (!Number.isFinite(max) || max <= min) max = Math.max(min + 60_000, now);
    if (win.ms !== Infinity) {
      // Window ends a little after now so scheduled items just ahead stay visible
      const lead = win.ms * 0.2;
      return { min: now - win.ms, max: now + lead };
    }
    const pad = anyLive ? Math.max((max - min) * 0.04, 20_000) : 0;
    return { min, max: Math.max(max, anyLive ? now : max) + pad };
  }

  // EMs that have anything inside the domain. While following now: running and due services first,
  // newest on top (the ledger defaults to the newest running EM, so it is the first row), then
  // completed ones (latest end on top).
  const following = !aiRange && !fitHighlight && activeWindow !== 'all';
  const visibleEMs = useMemo(() => {
    if (!domain) return [];
    const inView = filteredEMs.filter((em) => {
      const b = emBounds(em, now);
      return b.end >= domain.min && b.start <= domain.max;
    });
    if (!following) return inView;
    const rank = (em: EM) => (emPhase(em, now) === 'done' ? 1 : 0);
    return [...inView].sort((a, b) => {
      const r = rank(a) - rank(b);
      if (r !== 0) return r;
      const ba = emBounds(a, now);
      const bb = emBounds(b, now);
      return rank(a) === 0 ? bb.start - ba.start : bb.end - ba.end;
    });
  }, [filteredEMs, domain, now, following]);

  // Geometry
  const smH = config.display.smHeight;
  const cmH = config.display.cmHeight;
  // Dense rows (about 51px at the defaults) so a 1440x900 screen shows 15+ services
  const PAD_T = 7;
  const ROW_H = Math.max(48, PAD_T + smH + 4 + 2 * (cmH + 3) + 8);
  const svgWidth = Math.max(containerWidth, MIN_WIDTH) * config.zoom.level;
  const graphW = svgWidth - LABEL_W - RIGHT_PAD;
  const rowsH = Math.max(visibleEMs.length * ROW_H + 8, 120);

  const x = useCallback(
    (ms: number) => {
      if (!domain) return LABEL_W;
      const clamped = Math.min(Math.max(ms, domain.min), domain.max);
      return LABEL_W + ((clamped - domain.min) / (domain.max - domain.min)) * graphW;
    },
    [domain, graphW]
  );

  const ticks = useMemo<Tick[]>(() => {
    if (!domain) return [];
    const { major, minor } = tickIntervals(domain.max - domain.min, graphW);
    const out: Tick[] = [];
    for (let t = Math.ceil(domain.min / minor) * minor; t <= domain.max; t += minor) {
      out.push({ ms: t, x: x(t), isMajor: t % major === 0 });
    }
    return out.filter((t) => {
      if (config.display.tickMode === 'major') return t.isMajor;
      if (config.display.tickMode === 'minor') return !t.isMajor;
      return true;
    });
  }, [domain, x, graphW, config.display.tickMode]);

  // Bring the first highlighted EM into view when the assistant sets a highlight
  const firstHighlightRow = visibleEMs.findIndex(
    (em) =>
      hlEm.includes(em.id) ||
      em.sms.some((sm) => hlSm.includes(sm.id) || sm.cms.some((cm) => hlCm.includes(cm.id)))
  );
  useEffect(() => {
    const el = scrollRef.current;
    if (!el || firstHighlightRow < 0) return;
    const reduce = window.matchMedia('(prefers-reduced-motion: reduce)').matches;
    el.scrollTo({ top: Math.max(firstHighlightRow * ROW_H - ROW_H, 0), behavior: reduce ? 'auto' : 'smooth' });
    // Only when the highlight itself changes, not on every live update
  }, [config.highlight]);

  const selectedEmId = useMemo(() => {
    if (!selection) return null;
    if (selection.kind === 'em') return selection.id;
    for (const em of ems) {
      if (selection.kind === 'sm' && em.sms.some((s) => s.id === selection.id)) return em.id;
      if (selection.kind === 'cm' && em.sms.some((s) => s.cms.some((c) => c.id === selection.id))) return em.id;
    }
    return null;
  }, [selection, ems]);

  // Every navigable item and the row it sits in
  const navKeys = useMemo(() => {
    const keys = new Map<string, number>();
    visibleEMs.forEach((em, row) => {
      keys.set(`em-${em.id}`, row);
      for (const sm of em.sms) {
        keys.set(`sm-${sm.id}`, row);
        for (const cm of sm.cms) keys.set(`cm-${cm.id}`, row);
      }
    });
    return keys;
  }, [visibleEMs]);
  const selectionKey = selection ? `${selection.kind}-${selection.id}` : null;
  const rovingKey =
    focusKey && navKeys.has(focusKey)
      ? focusKey
      : selectionKey && navKeys.has(selectionKey)
        ? selectionKey
        : visibleEMs.length > 0
          ? `em-${visibleEMs[0].id}`
          : null;

  // Draw only the rows in the scroll viewport plus a margin. The row holding the Tab stop and its
  // neighbours stay drawn, so the Tab stop never disappears and Up/Down always find a row.
  const firstDrawn = Math.floor((viewport.top - AXIS_H) / ROW_H) - OVERSCAN_ROWS;
  const lastDrawn = Math.ceil((viewport.top - AXIS_H + viewport.height) / ROW_H) + OVERSCAN_ROWS;
  const rovingRow = rovingKey ? (navKeys.get(rovingKey) ?? -10) : -10;
  const isDrawn = (row: number) => (row >= firstDrawn && row <= lastDrawn) || Math.abs(row - rovingRow) <= 1;

  /** Re-render on scroll only when the first visible row changes, not on every pixel. */
  const handleScroll = (e: React.UIEvent<HTMLDivElement>) => {
    const top = e.currentTarget.scrollTop;
    setViewport((v) => (Math.floor(v.top / ROW_H) === Math.floor(top / ROW_H) ? v : { ...v, top }));
    setPointer((prev) => (prev?.pinned ? null : prev));
  };

  // Row geometry as one stable object, so memoized rows skip redraws when nothing changed
  const showLabels = config.display.showLabels;
  const geo = useMemo<RowGeometry>(
    () => ({
      rowH: ROW_H,
      padT: PAD_T,
      smH,
      cmH,
      svgWidth,
      domainMin: domain?.min ?? 0,
      span: domain ? domain.max - domain.min : 0,
      showLabels,
    }),
    [ROW_H, smH, cmH, svgWidth, domain, showLabels]
  );

  /** Arrow keys: Left/Right move within a row (EM, then its SMs and CMs), Up/Down move between rows. */
  const handleNavKey = (e: React.KeyboardEvent<SVGSVGElement>) => {
    if (!['ArrowLeft', 'ArrowRight', 'ArrowUp', 'ArrowDown', 'Home', 'End'].includes(e.key)) return;
    const current = (document.activeElement as Element | null)?.closest('[data-nav]');
    if (!current) return;
    const svg = e.currentTarget;
    const row = Number(current.getAttribute('data-row'));
    const rowItems = (r: number) => Array.from(svg.querySelectorAll<SVGGElement>(`[data-row="${r}"]`));
    const items = rowItems(row);
    const idx = items.indexOf(current as SVGGElement);
    let target: SVGGElement | undefined;
    if (e.key === 'ArrowRight') target = items[idx + 1];
    else if (e.key === 'ArrowLeft') target = items[idx - 1];
    else if (e.key === 'Home') target = items[0];
    else if (e.key === 'End') target = items[items.length - 1];
    else {
      const next = rowItems(row + (e.key === 'ArrowDown' ? 1 : -1));
      target = next[Math.min(idx, next.length - 1)];
    }
    if (target) {
      e.preventDefault();
      target.focus();
    }
  };

  const timeAt = (clientX: number): number | null => {
    const el = scrollRef.current;
    if (!el || !domain) return null;
    const rect = el.getBoundingClientRect();
    const px = clientX - rect.left + el.scrollLeft;
    if (px < LABEL_W || px > LABEL_W + graphW) return null;
    return domain.min + ((px - LABEL_W) / graphW) * (domain.max - domain.min);
  };

  /** The item under the pointer, as "EM › SM › CM", from the row's data-path attribute. */
  const pathAt = (target: EventTarget) =>
    (target as Element).closest?.('[data-path]')?.getAttribute('data-path') ?? null;

  // Mouse and pen hover show the tooltip; touch has no hover, so a tap pins it instead
  const lastPointerType = useRef('mouse');
  const handlePointerMove = (e: React.PointerEvent) => {
    if (!config.features.tooltipEnabled || e.pointerType === 'touch') return;
    const ms = timeAt(e.clientX);
    setPointer((prev) => (prev?.pinned ? prev : ms === null ? null : { x: e.clientX, y: e.clientY, ms, path: pathAt(e.target), pinned: false }));
  };

  const handleClick = (e: React.MouseEvent) => {
    if (lastPointerType.current === 'touch') {
      const ms = timeAt(e.clientX);
      if (config.features.tooltipEnabled && ms !== null) {
        setPointer({ x: e.clientX, y: e.clientY, ms, path: pathAt(e.target), pinned: true });
      }
      return;
    }
    if (markerMs !== null) setMarkerMs(null);
  };

  const handleDoubleClick = (e: React.MouseEvent) => {
    if (!config.features.markerEnabled || lastPointerType.current === 'touch') return;
    const ms = timeAt(e.clientX);
    if (ms !== null) setMarkerMs(ms);
  };

  if (filteredEMs.length === 0 || !domain) {
    return (
      <div className="tl-empty">
        <p className="tl-empty-title">No EMs match this view</p>
        <p className="tl-empty-text">The current filter hides every EM. Reset the view to show all of them.</p>
      </div>
    );
  }

  const nowInRange = now >= domain.min && now <= domain.max;
  const showTicks = config.display.showTicks && config.display.tickMode !== 'none';
  const hiddenCount = filteredEMs.length - visibleEMs.length;
  const span = domain.max - domain.min;
  const majorFormat = span < 10 * 60000 ? formatClock : formatClockShort;

  return (
    <div className="tl">
      <div className="tl-guide">
        <div className="tl-window" role="group" aria-label="Time window">
          {aiRange ? (
            <span className="tl-window-ai">Range set by assistant</span>
          ) : (
            WINDOWS.map((w) => (
              <button
                key={w.key}
                type="button"
                className={`tl-window-btn${!fitHighlight && activeWindow === w.key ? ' is-active' : ''}`}
                aria-pressed={!fitHighlight && activeWindow === w.key}
                onClick={() => setWindowChoice(w.key)}
                title={w.key === 'all' ? 'Fit every EM' : `Follow the last ${w.label}`}
              >
                {w.label}
              </button>
            ))
          )}
        </div>
        {fitHighlight && <span className="tl-window-ai">Fitted to highlight</span>}
        <span className="tl-guide-span data">
          {formatClock(domain.min)} → {formatClock(domain.max)}
        </span>
        <span className="tl-guide-counts data">
          {totals.em} EM · {totals.sm} SM · {totals.cm} CM
        </span>
        {hiddenCount > 0 && (
          <span className="tl-guide-hidden">
            {hiddenCount} EM{hiddenCount === 1 ? '' : 's'} outside this window
          </span>
        )}
        <ul className="tl-legend" aria-label="Legend">
          <li><span className="sw sw-running" />Running</li>
          <li><span className="sw sw-scheduled" />Scheduled</li>
          <li><span className="sw sw-done" />Completed</li>
          <li><span className="sw sw-overrun" />CM past SM end</li>
        </ul>
      </div>

      <a className="skip-link" href="#timetable">
        Skip to timetable
      </a>
      <div
        className="tl-scroll"
        ref={scrollRef}
        onPointerDown={(e) => (lastPointerType.current = e.pointerType)}
        onPointerMove={handlePointerMove}
        onPointerLeave={() => setPointer((prev) => (prev?.pinned ? prev : null))}
        onScroll={handleScroll}
        onDoubleClick={handleDoubleClick}
        onClick={handleClick}
        style={{ cursor: markerMs !== null ? 'crosshair' : undefined }}
      >
        <div style={{ width: svgWidth }}>
          {/* Axis stays pinned while rows scroll */}
          <svg className="tl-axis" width={svgWidth} height={AXIS_H} aria-hidden="true">
            {showTicks &&
              ticks.map((t) =>
                t.isMajor ? (
                  <g key={t.ms}>
                    {/* Skip labels the now flag would cover */}
                    {showLabels && !(nowInRange && Math.abs(t.x - x(now)) < 76) && (
                      <text className="tl-tick-label" x={t.x} y={15} textAnchor="middle">
                        {majorFormat(t.ms)}
                      </text>
                    )}
                    <line className="tl-tick-major" x1={t.x} x2={t.x} y1={22} y2={AXIS_H} />
                  </g>
                ) : (
                  <line key={t.ms} className="tl-tick-minor" x1={t.x} x2={t.x} y1={28} y2={AXIS_H} />
                )
              )}
            {nowInRange && (
              <g className="tl-now-flag">
                <rect x={x(now) - 36} y={3} width={72} height={19} rx={2} />
                <text x={x(now)} y={16.5} textAnchor="middle">{formatClock(now)}</text>
              </g>
            )}
          </svg>

          <svg className="tl-rows" width={svgWidth} height={rowsH} onKeyDown={handleNavKey} aria-label="EM rows; arrow keys move between items">
            {showTicks &&
              ticks.map((t) => (
                <line key={t.ms} className={t.isMajor ? 'tl-grid-major' : 'tl-grid-minor'} x1={t.x} x2={t.x} y1={0} y2={rowsH} />
              ))}

            {visibleEMs.length === 0 && (
              <text className="tl-window-empty" x={LABEL_W} y={48}>
                No EM has activity in this window. Pick a longer window or All.
              </text>
            )}

            {visibleEMs.map((em, i) => {
              if (!isDrawn(i)) return null;
              const phase = emPhase(em, now);
              return (
                <EMRow
                  key={em.id}
                  em={em}
                  index={i}
                  phase={phase}
                  now={now}
                  x={x}
                  geo={geo}
                  highlightCfg={config.highlight}
                  customColors={customColors}
                  selection={selection}
                  rowSelected={em.id === selectedEmId}
                  rovingKey={rovingKey}
                  onSelect={onSelect}
                  onNavFocus={setFocusKey}
                />
              );
            })}

            {nowInRange && <line className="tl-now" x1={x(now)} x2={x(now)} y1={0} y2={rowsH} />}
            {markerMs !== null && <line className="tl-marker" x1={x(markerMs)} x2={x(markerMs)} y1={0} y2={rowsH} />}
          </svg>
        </div>
      </div>

      {config.features.tooltipEnabled && pointer && (
        <div
          ref={tooltipRef}
          className={`tl-tooltip${pointer.pinned ? ' is-pinned' : ''}`}
          style={{ left: pointer.x + 14, top: pointer.y + 14 }}
          role="status"
        >
          <div className="tl-tooltip-time data">{formatClock(pointer.ms)}</div>
          {markerMs !== null && <div className="tl-tooltip-delta data">Δ {formatDelta(pointer.ms - markerMs)} from marker</div>}
          {pointer.path && <div className="tl-tooltip-path">{pointer.path}</div>}
          {pointer.pinned && (
            <div className="tl-tooltip-actions">
              {config.features.markerEnabled && (
                <button type="button" className="btn btn-quiet" onClick={() => setMarkerMs(pointer.ms)}>
                  Set marker
                </button>
              )}
              {markerMs !== null && (
                <button type="button" className="btn btn-quiet" onClick={() => setMarkerMs(null)}>
                  Clear marker
                </button>
              )}
              <button type="button" className="btn btn-quiet" onClick={() => setPointer(null)}>
                Close
              </button>
            </div>
          )}
        </div>
      )}
    </div>
  );
};

export default ConfigurableTimeline;
