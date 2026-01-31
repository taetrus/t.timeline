import { RecordingState } from '../types';
import './MicrophoneButton.css';

interface MicrophoneButtonProps {
  recordingState: RecordingState;
  onClick: () => void;
  disabled?: boolean;
  error?: string | null;
  isSupported?: boolean;
}

const MicrophoneButton = ({
  recordingState,
  onClick,
  disabled = false,
  error,
  isSupported = true,
}: MicrophoneButtonProps) => {
  const getTitle = () => {
    if (!isSupported) return 'Speech recording not supported';
    if (error) return error;
    switch (recordingState) {
      case 'recording':
        return 'Click to stop recording';
      case 'transcribing':
        return 'Transcribing...';
      default:
        return 'Click to start recording';
    }
  };

  const getAriaLabel = () => {
    switch (recordingState) {
      case 'recording':
        return 'Stop recording';
      case 'transcribing':
        return 'Transcribing audio';
      default:
        return 'Start voice recording';
    }
  };

  const isDisabled = disabled || !isSupported || recordingState === 'transcribing';

  return (
    <button
      type="button"
      className={`mic-button ${recordingState} ${error ? 'has-error' : ''}`}
      onClick={onClick}
      disabled={isDisabled}
      title={getTitle()}
      aria-label={getAriaLabel()}
    >
      {recordingState === 'transcribing' ? (
        <span className="mic-spinner" />
      ) : (
        <svg
          className="mic-icon"
          viewBox="0 0 24 24"
          fill="none"
          stroke="currentColor"
          strokeWidth="2"
          strokeLinecap="round"
          strokeLinejoin="round"
        >
          <path d="M12 1a3 3 0 0 0-3 3v8a3 3 0 0 0 6 0V4a3 3 0 0 0-3-3z" />
          <path d="M19 10v2a7 7 0 0 1-14 0v-2" />
          <line x1="12" y1="19" x2="12" y2="23" />
          <line x1="8" y1="23" x2="16" y2="23" />
        </svg>
      )}
      {error && <span className="mic-error-badge">!</span>}
    </button>
  );
};

export default MicrophoneButton;
