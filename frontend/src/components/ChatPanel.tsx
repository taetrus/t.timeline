import { useState, useRef, useEffect, useCallback, Fragment, RefObject } from 'react';
import { PanelRightClose, Send } from 'lucide-react';
import { ChatMessage, ModelStatus } from '../types';
import ModelSelector from './ModelSelector';
import MicrophoneButton from './MicrophoneButton';
import SpeechSettingsDropdown, { useSpeechSettings } from './SpeechSettings';
import { useSpeechRecording } from '../hooks/useSpeechRecording';
import './ChatPanel.css';

interface ChatPanelProps {
  messages: ChatMessage[];
  onSendMessage: (message: string) => Promise<void> | void;
  onClearChat?: () => void;
  onModelChange?: (modelId: string) => void;
  onModelStatus?: (status: ModelStatus) => void;
  /** Names that exist on the timeline; these become links in assistant replies. */
  knownNames: Set<string>;
  onNameClick: (name: string) => void;
  onCollapse: () => void;
  inputRef: RefObject<HTMLTextAreaElement>;
}

const NAME_PATTERN = /\b((?:EM|SM|CM)\d+)\b/g;

const EXAMPLE_QUERIES = [
  'Which EMs are running now?',
  'What SMs does EM1 have?',
  'Highlight the longest SM',
  'Create a new EM called EM9',
];

const ChatPanel = ({
  messages,
  onSendMessage,
  onClearChat,
  onModelChange,
  onModelStatus,
  knownNames,
  onNameClick,
  onCollapse,
  inputRef,
}: ChatPanelProps) => {
  const [input, setInput] = useState('');
  const [isLoading, setIsLoading] = useState(false);
  const logRef = useRef<HTMLDivElement>(null);
  const { settings: speechSettings, updateSettings: updateSpeechSettings } = useSpeechSettings();

  const send = useCallback(
    async (text: string) => {
      setIsLoading(true);
      try {
        await onSendMessage(text);
      } finally {
        setIsLoading(false);
      }
    },
    [onSendMessage]
  );

  // After transcription: auto-send, or fill the input for review
  const handleTranscriptionComplete = useCallback(
    async (text: string) => {
      if (speechSettings.autoSendAfterTranscription) {
        await send(text);
      } else {
        setInput(text);
        inputRef.current?.focus();
      }
    },
    [speechSettings.autoSendAfterTranscription, send, inputRef]
  );

  const {
    recordingState,
    toggleRecording,
    error: speechError,
    isSupported: isSpeechSupported,
  } = useSpeechRecording({
    onTranscriptionComplete: handleTranscriptionComplete,
    language: speechSettings.language,
  });

  // Scroll only the log; scrollIntoView would also scroll the page on stacked (mobile) layouts
  useEffect(() => {
    const log = logRef.current;
    if (log) log.scrollTo({ top: log.scrollHeight, behavior: 'smooth' });
  }, [messages, isLoading]);

  const submitMessage = async () => {
    const message = input.trim();
    if (!message || isLoading) return;
    setInput('');
    await send(message);
  };

  const handleKeyDown = (e: React.KeyboardEvent<HTMLTextAreaElement>) => {
    if ((e.ctrlKey || e.metaKey) && e.key === 'Enter') {
      e.preventDefault();
      submitMessage();
    } else if (e.key === 'Escape') {
      e.currentTarget.blur();
    }
  };

  /** Turns known EM/SM/CM names in a reply into buttons that select them on the timeline. */
  const renderContent = (content: string) =>
    content.split(NAME_PATTERN).map((part, i) =>
      i % 2 === 1 && knownNames.has(part) ? (
        <button key={i} type="button" className="chat-name" onClick={() => onNameClick(part)} title={`Show ${part} on the timeline`}>
          {part}
        </button>
      ) : (
        <Fragment key={i}>{part}</Fragment>
      )
    );

  const busy = isLoading || recordingState !== 'idle';

  return (
    <section className="chat" aria-label="Assistant">
      <header className="chat-head">
        <div className="chat-head-row">
          <h2 className="chat-title">Assistant</h2>
          {messages.length > 0 && onClearChat && (
            <button type="button" className="btn btn-quiet" onClick={onClearChat} title="Clear the conversation and its server session">
              Clear
            </button>
          )}
          <button type="button" className="btn btn-icon btn-quiet" onClick={onCollapse} aria-label="Hide assistant" title="Hide assistant">
            <PanelRightClose aria-hidden="true" />
          </button>
        </div>
        <ModelSelector onModelChange={onModelChange} onStatusChange={onModelStatus} />
      </header>

      <div className="chat-log" ref={logRef} aria-live="polite">
        {messages.length === 0 && (
          <div className="chat-welcome">
            <h3>Ask about the timeline</h3>
            <p>Questions, changes and view commands all work. Names like EM3 in replies select the item.</p>
            <div className="chat-examples">
              {EXAMPLE_QUERIES.map((query) => (
                <button
                  key={query}
                  type="button"
                  className="chat-example"
                  onClick={() => {
                    setInput(query);
                    inputRef.current?.focus();
                  }}
                >
                  {query}
                </button>
              ))}
            </div>
          </div>
        )}

        {messages.map((message, index) => (
          <div key={index} className={`chat-msg is-${message.role}`}>
            <span className="visually-hidden">{message.role === 'user' ? 'You:' : 'Assistant:'}</span>
            <div className="chat-msg-body">
              {message.role === 'assistant' ? renderContent(message.content) : message.content}
            </div>
          </div>
        ))}

        {isLoading && (
          <div className="chat-msg is-assistant">
            <div className="chat-typing" aria-label="Assistant is answering">
              <span />
              <span />
              <span />
            </div>
          </div>
        )}

      </div>

      <form
        className="chat-form"
        onSubmit={(e) => {
          e.preventDefault();
          submitMessage();
        }}
      >
        <label htmlFor="chat-input" className="visually-hidden">
          Message the assistant
        </label>
        <textarea
          id="chat-input"
          ref={inputRef}
          className="chat-input"
          placeholder={recordingState === 'recording' ? 'Listening…' : 'Ask or command…'}
          value={input}
          onChange={(e) => setInput(e.target.value)}
          onKeyDown={handleKeyDown}
          disabled={busy}
          rows={3}
        />
        <div className="chat-actions">
          <MicrophoneButton
            recordingState={recordingState}
            onClick={toggleRecording}
            disabled={isLoading}
            error={speechError}
            isSupported={isSpeechSupported}
          />
          <SpeechSettingsDropdown settings={speechSettings} onSettingsChange={updateSpeechSettings} />
          <span className="chat-hint">
            <kbd>Ctrl</kbd>+<kbd>Enter</kbd> to send
          </span>
          <button type="submit" className="btn" disabled={!input.trim() || busy}>
            <Send aria-hidden="true" />
            Send
          </button>
        </div>
        {speechError && <p className="chat-error" role="alert">{speechError}</p>}
      </form>
    </section>
  );
};

export default ChatPanel;
