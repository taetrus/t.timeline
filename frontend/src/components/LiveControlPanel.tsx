import { LiveStatus } from '../types';
import './LiveControlPanel.css';

interface LiveControlPanelProps {
  status: LiveStatus | null;
  onStart: () => void;
  onStop: () => void;
  onReset: () => void;
  onSpeedChange: (speed: number) => void;
  disabled?: boolean;
}

export function LiveControlPanel({
  status,
  onStart,
  onStop,
  onReset,
  onSpeedChange,
  disabled = false,
}: LiveControlPanelProps) {
  const isRunning = status?.running ?? false;
  const speedMultiplier = status?.speedMultiplier ?? 10;
  const generatedCount = status?.generatedEMCount ?? 0;

  return (
    <div className="live-control-panel">
      <div className="live-control-header">
        <h3>Live Feed</h3>
        <div className={`status-indicator ${isRunning ? 'running' : 'stopped'}`}>
          <span className="status-dot"></span>
          {isRunning ? 'Running' : 'Stopped'}
        </div>
      </div>

      <div className="live-control-row">
        <div className="live-controls">
          <button
            className="control-btn start-btn"
            onClick={onStart}
            disabled={disabled || isRunning}
            title="Start generating live timeline data"
          >
            <span className="btn-icon">&#9658;</span>
            Start
          </button>

          <button
            className="control-btn stop-btn"
            onClick={onStop}
            disabled={disabled || !isRunning}
            title="Stop generating live data"
          >
            <span className="btn-icon">&#9632;</span>
            Stop
          </button>

          <button
            className="control-btn reset-btn"
            onClick={onReset}
            disabled={disabled}
            title="Reset and delete all live-generated data"
          >
            <span className="btn-icon">&#8634;</span>
            Reset
          </button>
        </div>

        <div className="speed-control">
          <label htmlFor="speed-slider">
            Speed: <span className="speed-value">{speedMultiplier}x</span>
          </label>
          <input
            id="speed-slider"
            type="range"
            min="1"
            max="50"
            step="1"
            value={speedMultiplier}
            onChange={(e) => onSpeedChange(Number(e.target.value))}
            disabled={disabled}
            className="speed-slider"
          />
        </div>

        <div className="live-stats">
          <div className="stat">
            <span className="stat-label">EMs:</span>
            <span className="stat-value">{generatedCount}</span>
          </div>
          {status?.currentEMId && (
            <div className="stat">
              <span className="stat-label">EM:</span>
              <span className="stat-value">#{status.currentEMId}</span>
            </div>
          )}
          {status?.currentSMId && (
            <div className="stat">
              <span className="stat-label">SM:</span>
              <span className="stat-value">#{status.currentSMId}</span>
            </div>
          )}
        </div>
      </div>
    </div>
  );
}

export default LiveControlPanel;
