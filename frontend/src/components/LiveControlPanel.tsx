import { Play, Square, RotateCcw } from 'lucide-react';
import { LiveStatus } from '../types';
import './LiveControlPanel.css';

interface LiveControlPanelProps {
  status: LiveStatus | null;
  onStart: () => void;
  onStop: () => void;
  onReset: () => void;
  onSpeedChange: (speed: number) => void;
  disabled?: boolean;
  /** The backend or its live stream is unreachable: the last known status may be stale. */
  offline?: boolean;
}

export function LiveControlPanel({
  status,
  onStart,
  onStop,
  onReset,
  onSpeedChange,
  disabled = false,
  offline = false,
}: LiveControlPanelProps) {
  const isRunning = !offline && (status?.running ?? false);
  const speed = status?.speedMultiplier ?? 10;
  // Until the first status arrives, claim nothing: no "Stopped", no Start button
  const unknown = status === null;
  const off = disabled || unknown || offline;

  return (
    <div className="live" role="group" aria-label="Live feed">
      <span className={`live-pill${isRunning ? ' is-running' : ''}`} aria-live="polite">
        {offline ? (
          'Offline'
        ) : unknown ? (
          'Checking…'
        ) : isRunning ? (
          <>
            Live <span className="data">{speed}×</span>
          </>
        ) : (
          'Stopped'
        )}
      </span>

      {isRunning ? (
        <button className="btn" onClick={onStop} disabled={off} title="Stop generating live data">
          <Square aria-hidden="true" />
          Stop
        </button>
      ) : (
        <button className="btn btn-primary" onClick={onStart} disabled={off} title="Start generating live timeline data">
          <Play aria-hidden="true" />
          Start live feed
        </button>
      )}

      <button
        className="btn btn-quiet"
        onClick={onReset}
        disabled={off}
        title="Delete all data the live feed generated"
      >
        <RotateCcw aria-hidden="true" />
        Reset
      </button>

      <label className="live-speed">
        <span>Speed</span>
        <input
          type="range"
          min="1"
          max="50"
          step="1"
          value={speed}
          onChange={(e) => onSpeedChange(Number(e.target.value))}
          disabled={off}
          aria-valuetext={`${speed} times real time`}
        />
        <span className="live-speed-value data">{speed}×</span>
      </label>
    </div>
  );
}

export default LiveControlPanel;
