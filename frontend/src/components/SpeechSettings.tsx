import { useState, useEffect, useCallback } from 'react';
import { SpeechSettings as SpeechSettingsType } from '../types';
import './SpeechSettings.css';

const STORAGE_KEY = 'timeline-speech-settings';

const DEFAULT_SETTINGS: SpeechSettingsType = {
  autoSendAfterTranscription: false,
};

export function useSpeechSettings() {
  const [settings, setSettings] = useState<SpeechSettingsType>(() => {
    try {
      const stored = localStorage.getItem(STORAGE_KEY);
      if (stored) {
        return { ...DEFAULT_SETTINGS, ...JSON.parse(stored) };
      }
    } catch (e) {
      console.error('[SpeechSettings] Failed to load settings:', e);
    }
    return DEFAULT_SETTINGS;
  });

  useEffect(() => {
    try {
      localStorage.setItem(STORAGE_KEY, JSON.stringify(settings));
    } catch (e) {
      console.error('[SpeechSettings] Failed to save settings:', e);
    }
  }, [settings]);

  const updateSettings = useCallback((updates: Partial<SpeechSettingsType>) => {
    setSettings(prev => ({ ...prev, ...updates }));
  }, []);

  return { settings, updateSettings };
}

interface SpeechSettingsProps {
  settings: SpeechSettingsType;
  onSettingsChange: (updates: Partial<SpeechSettingsType>) => void;
}

const SpeechSettingsDropdown = ({ settings, onSettingsChange }: SpeechSettingsProps) => {
  const [isOpen, setIsOpen] = useState(false);

  return (
    <div className="speech-settings">
      <button
        type="button"
        className={`speech-settings-toggle ${isOpen ? 'open' : ''}`}
        onClick={() => setIsOpen(!isOpen)}
        title="Voice settings"
        aria-label="Voice settings"
        aria-expanded={isOpen}
      >
        <svg
          className="settings-icon"
          viewBox="0 0 24 24"
          fill="none"
          stroke="currentColor"
          strokeWidth="2"
          strokeLinecap="round"
          strokeLinejoin="round"
        >
          <circle cx="12" cy="12" r="3" />
          <path d="M19.4 15a1.65 1.65 0 0 0 .33 1.82l.06.06a2 2 0 0 1 0 2.83 2 2 0 0 1-2.83 0l-.06-.06a1.65 1.65 0 0 0-1.82-.33 1.65 1.65 0 0 0-1 1.51V21a2 2 0 0 1-2 2 2 2 0 0 1-2-2v-.09A1.65 1.65 0 0 0 9 19.4a1.65 1.65 0 0 0-1.82.33l-.06.06a2 2 0 0 1-2.83 0 2 2 0 0 1 0-2.83l.06-.06a1.65 1.65 0 0 0 .33-1.82 1.65 1.65 0 0 0-1.51-1H3a2 2 0 0 1-2-2 2 2 0 0 1 2-2h.09A1.65 1.65 0 0 0 4.6 9a1.65 1.65 0 0 0-.33-1.82l-.06-.06a2 2 0 0 1 0-2.83 2 2 0 0 1 2.83 0l.06.06a1.65 1.65 0 0 0 1.82.33H9a1.65 1.65 0 0 0 1-1.51V3a2 2 0 0 1 2-2 2 2 0 0 1 2 2v.09a1.65 1.65 0 0 0 1 1.51 1.65 1.65 0 0 0 1.82-.33l.06-.06a2 2 0 0 1 2.83 0 2 2 0 0 1 0 2.83l-.06.06a1.65 1.65 0 0 0-.33 1.82V9a1.65 1.65 0 0 0 1.51 1H21a2 2 0 0 1 2 2 2 2 0 0 1-2 2h-.09a1.65 1.65 0 0 0-1.51 1z" />
        </svg>
      </button>

      {isOpen && (
        <>
          <div className="speech-settings-backdrop" onClick={() => setIsOpen(false)} />
          <div className="speech-settings-dropdown">
            <div className="speech-settings-header">Voice Settings</div>
            <label className="speech-settings-option">
              <input
                type="checkbox"
                checked={settings.autoSendAfterTranscription}
                onChange={(e) => onSettingsChange({ autoSendAfterTranscription: e.target.checked })}
              />
              <span className="checkbox-label">Auto-send after transcription</span>
            </label>
            <p className="speech-settings-hint">
              {settings.autoSendAfterTranscription
                ? 'Voice messages will be sent automatically'
                : 'Transcribed text will appear in the input field for review'}
            </p>
          </div>
        </>
      )}
    </div>
  );
};

export default SpeechSettingsDropdown;
