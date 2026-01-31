import { useState, useRef, useEffect, useCallback } from 'react';
import { ChatMessage } from '../types';
import ModelSelector from './ModelSelector';
import MicrophoneButton from './MicrophoneButton';
import SpeechSettingsDropdown, { useSpeechSettings } from './SpeechSettings';
import { useSpeechRecording } from '../hooks/useSpeechRecording';
import './ChatPanel.css';

interface ChatPanelProps {
  messages: ChatMessage[];
  onSendMessage: (message: string) => void;
  onClearChat?: () => void;
  onModelChange?: (modelId: string) => void;
}

const ChatPanel = ({ messages, onSendMessage, onClearChat, onModelChange }: ChatPanelProps) => {
  const [input, setInput] = useState('');
  const [isLoading, setIsLoading] = useState(false);
  const messagesEndRef = useRef<HTMLDivElement>(null);
  const { settings: speechSettings, updateSettings: updateSpeechSettings } = useSpeechSettings();

  // Handle transcription completion - either auto-send or fill input
  const handleTranscriptionComplete = useCallback(async (text: string) => {
    if (speechSettings.autoSendAfterTranscription) {
      // Auto-send mode: directly send the message
      console.log('[ChatPanel] Auto-sending transcription:', text);
      setIsLoading(true);
      try {
        await onSendMessage(text);
      } finally {
        setIsLoading(false);
      }
    } else {
      // Manual mode: fill input for user to review/edit
      console.log('[ChatPanel] Filling input with transcription:', text);
      setInput(text);
    }
  }, [speechSettings.autoSendAfterTranscription, onSendMessage]);

  const {
    recordingState,
    toggleRecording,
    error: speechError,
    isSupported: isSpeechSupported,
  } = useSpeechRecording({
    onTranscriptionComplete: handleTranscriptionComplete,
    language: speechSettings.language,
  });

  useEffect(() => {
    scrollToBottom();
  }, [messages]);

  const scrollToBottom = () => {
    messagesEndRef.current?.scrollIntoView({ behavior: 'smooth' });
  };

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    submitMessage();
  };

  const submitMessage = async () => {
    console.log('[DEBUG] ChatPanel.submitMessage called, input:', input, 'isLoading:', isLoading);
    if (!input.trim() || isLoading) {
      console.log('[DEBUG] Returning early - input empty:', !input.trim(), 'isLoading:', isLoading);
      return;
    }

    const message = input.trim();
    setInput('');
    setIsLoading(true);
    console.log('[DEBUG] Calling onSendMessage with:', message);

    try {
      await onSendMessage(message);
      console.log('[DEBUG] onSendMessage completed');
    } finally {
      setIsLoading(false);
      console.log('[DEBUG] isLoading set to false');
    }
  };

  const handleKeyDown = (e: React.KeyboardEvent<HTMLTextAreaElement>) => {
    // Ctrl+Enter or Cmd+Enter to send
    if ((e.ctrlKey || e.metaKey) && e.key === 'Enter') {
      e.preventDefault();
      submitMessage();
    }
  };

  const exampleQueries = [
    'Show me all EMs',
    'What SMs are there for E1?',
    'Create a new EM called E9',
    'List all CMs',
  ];

  return (
    <div className="chat-panel">
      <div className="chat-header">
        <div className="chat-header-top">
          <h3>AI Assistant</h3>
          {messages.length > 0 && onClearChat && (
            <button className="clear-chat-btn" onClick={onClearChat} title="Clear chat history">
              Clear
            </button>
          )}
        </div>
        <p>Ask questions about your timeline data</p>
        <ModelSelector onModelChange={onModelChange} />
      </div>

      <div className="chat-messages">
        {messages.length === 0 && (
          <div className="chat-welcome">
            <h4>Welcome!</h4>
            <p>I can help you explore and manage your timeline data. Try asking:</p>
            <div className="example-queries">
              {exampleQueries.map((query, index) => (
                <button
                  key={index}
                  className="example-query"
                  onClick={() => setInput(query)}
                >
                  {query}
                </button>
              ))}
            </div>
          </div>
        )}

        {messages.map((message, index) => (
          <div key={index} className={`message ${message.role}`}>
            <div className="message-role">
              {message.role === 'user' ? 'You' : 'AI'}
            </div>
            <div className="message-content">{message.content}</div>
          </div>
        ))}

        {isLoading && (
          <div className="message assistant">
            <div className="message-role">AI</div>
            <div className="message-content typing">
              <span></span>
              <span></span>
              <span></span>
            </div>
          </div>
        )}

        <div ref={messagesEndRef} />
      </div>

      <form className="chat-input-form" onSubmit={handleSubmit}>
        <div className="chat-input-container">
          <textarea
            className="chat-input"
            placeholder="Ask me anything about your timeline... (Ctrl+Enter to send)"
            value={input}
            onChange={(e) => setInput(e.target.value)}
            onKeyDown={handleKeyDown}
            disabled={isLoading || recordingState !== 'idle'}
            rows={3}
          />
          <div className="chat-input-actions">
            <div className="chat-input-left-actions">
              <MicrophoneButton
                recordingState={recordingState}
                onClick={toggleRecording}
                disabled={isLoading}
                error={speechError}
                isSupported={isSpeechSupported}
              />
              <SpeechSettingsDropdown
                settings={speechSettings}
                onSettingsChange={updateSpeechSettings}
              />
            </div>
            <button
              type="submit"
              className="chat-send-button"
              disabled={!input.trim() || isLoading || recordingState !== 'idle'}
            >
              Send
            </button>
          </div>
        </div>
      </form>
    </div>
  );
};

export default ChatPanel;
