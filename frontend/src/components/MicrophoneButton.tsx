import { Mic, Square, LoaderCircle } from 'lucide-react';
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
        <LoaderCircle className="mic-icon mic-spin" aria-hidden="true" />
      ) : recordingState === 'recording' ? (
        <Square className="mic-icon" aria-hidden="true" />
      ) : (
        <Mic className="mic-icon" aria-hidden="true" />
      )}
      {error && <span className="mic-error-dot" aria-hidden="true" />}
    </button>
  );
};

export default MicrophoneButton;
