import type { EM } from './types';

// Time helpers shared by the timeline, the ledger and the top bar.
// All times display as 24-hour HH:MM:SS so seconds are never rounded away.

const CLOCK = new Intl.DateTimeFormat('en-GB', {
  hour: '2-digit',
  minute: '2-digit',
  second: '2-digit',
  hour12: false,
});

const CLOCK_SHORT = new Intl.DateTimeFormat('en-GB', {
  hour: '2-digit',
  minute: '2-digit',
  hour12: false,
});

/** An item with no end time is still running. */
export const isRunning = (endTime: string | null | undefined): boolean => !endTime;

/** End time in ms; a running item ends at `now`. */
export const endMs = (endTime: string | null | undefined, now: number): number =>
  endTime ? new Date(endTime).getTime() : now;

export const startMs = (startTime: string | null | undefined): number =>
  startTime ? new Date(startTime).getTime() : NaN;

// Intl throws on an invalid date; a display helper shows a dash instead of taking the page down
export const formatClock = (ms: number): string => (Number.isFinite(ms) ? CLOCK.format(new Date(ms)) : '—');

export const formatClockShort = (ms: number): string => (Number.isFinite(ms) ? CLOCK_SHORT.format(new Date(ms)) : '—');

/** 9m 02s, 1h 04m 10s, 45s */
export const formatDuration = (ms: number): string => {
  const total = Math.max(0, Math.floor(ms / 1000));
  const h = Math.floor(total / 3600);
  const m = Math.floor((total % 3600) / 60);
  const s = total % 60;
  const ss = s.toString().padStart(2, '0');
  if (h > 0) return `${h}h ${m.toString().padStart(2, '0')}m ${ss}s`;
  if (m > 0) return `${m}m ${ss}s`;
  return `${s}s`;
};

/** +1:05 / -0:30, used for the marker delta in the tooltip. */
export const formatDelta = (deltaMs: number): string => {
  const sign = deltaMs >= 0 ? '+' : '-';
  const total = Math.floor(Math.abs(deltaMs) / 1000);
  const h = Math.floor(total / 3600);
  const m = Math.floor((total % 3600) / 60);
  const s = (total % 60).toString().padStart(2, '0');
  return h > 0 ? `${sign}${h}:${m.toString().padStart(2, '0')}:${s}` : `${sign}${m}:${s}`;
};

/**
 * Where an item stands relative to `now`, in timetable terms.
 * The live generator writes simulated time: it creates SMs and CMs with their planned
 * end, and an EM's simulated clock can run ahead of the wall clock. So "running" is
 * start ≤ now < end (or no end yet), and an item that starts after now is "scheduled".
 */
export type Phase = 'scheduled' | 'running' | 'done';

export const phaseOf = (startTime: string | null | undefined, endTime: string | null | undefined, now: number): Phase => {
  if (startMs(startTime) > now) return 'scheduled';
  if (!endTime || new Date(endTime).getTime() > now) return 'running';
  return 'done';
};

/**
 * An EM runs while any SM runs, or while it has completed SMs and SMs still due.
 * The live feed sends EM_CREATED before the first SM_CREATED, so an EM can briefly
 * have no SMs: its own start and end times decide then.
 */
export const emPhase = (em: EM, now: number): Phase => {
  if (em.sms.length === 0) return phaseOf(em.startTime, em.endTime, now);
  const phases = em.sms.map((s) => phaseOf(s.startTime, s.endTime, now));
  if (phases.includes('running')) return 'running';
  if (phases.includes('scheduled')) return phases.includes('done') ? 'running' : 'scheduled';
  return 'done';
};
