import { useState, useEffect } from 'react';
import { timelineApi } from './api';
import { Entity, ChatMessage, TimelineConfig } from './types';
import ConfigurableTimeline from './components/ConfigurableTimeline';
import ChatPanel from './components/ChatPanel';
import './App.css';

function App() {
  const [entities, setEntities] = useState<Entity[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [chatMessages, setChatMessages] = useState<ChatMessage[]>([]);
  const [timelineConfig, setTimelineConfig] = useState<Partial<TimelineConfig>>({});
  const [chatSessionId, setChatSessionId] = useState<string | undefined>(undefined);

  useEffect(() => {
    loadEntities();
  }, []);

  const loadEntities = async () => {
    try {
      setLoading(true);
      const data = await timelineApi.getAllEntities();
      setEntities(data);
      setError(null);
    } catch (err) {
      setError('Failed to load timeline data');
      console.error(err);
    } finally {
      setLoading(false);
    }
  };

  const handleSendMessage = async (message: string) => {
    const userMessage: ChatMessage = { role: 'user', content: message };
    setChatMessages((prev) => [...prev, userMessage]);

    try {
      const result = await timelineApi.chat(message, chatSessionId);

      // Store the session ID for subsequent messages
      if (result.sessionId && result.sessionId !== chatSessionId) {
        setChatSessionId(result.sessionId);
      }

      const assistantMessage: ChatMessage = { role: 'assistant', content: result.response };
      setChatMessages((prev) => [...prev, assistantMessage]);

      // Apply config if AI returned one
      if (result.config) {
        setTimelineConfig(result.config);
      }

      // Reload entities after AI interaction (might have created new data)
      await loadEntities();
    } catch (err) {
      const errorMessage: ChatMessage = {
        role: 'assistant',
        content: 'Sorry, I encountered an error processing your request.',
      };
      setChatMessages((prev) => [...prev, errorMessage]);
      console.error(err);
    }
  };

  const handleResetConfig = () => {
    setTimelineConfig({});
  };

  const handleClearChat = async () => {
    if (chatSessionId) {
      try {
        await timelineApi.clearChatSession(chatSessionId);
      } catch (err) {
        console.error('Failed to clear session on server:', err);
      }
    }
    setChatMessages([]);
    setChatSessionId(undefined);
  };

  if (loading) {
    return (
      <div className="app">
        <div className="loading">Loading timeline data...</div>
      </div>
    );
  }

  if (error) {
    return (
      <div className="app">
        <div className="error">{error}</div>
        <button onClick={loadEntities}>Retry</button>
      </div>
    );
  }

  const hasConfigChanges = Object.keys(timelineConfig).length > 0;

  return (
    <div className="app">
      <header className="app-header">
        <h1>Timeline Viewer</h1>
        <p>Hierarchical tracking with AI Assistant</p>
        {hasConfigChanges && (
          <button className="reset-config-btn" onClick={handleResetConfig}>
            Reset View
          </button>
        )}
      </header>

      <div className="app-content">
        <div className="timeline-section">
          <h2>Timeline Graph</h2>
          <ConfigurableTimeline entities={entities} config={timelineConfig} />
        </div>

        <div className="chat-section">
          <ChatPanel
            messages={chatMessages}
            onSendMessage={handleSendMessage}
            onClearChat={handleClearChat}
          />
        </div>
      </div>
    </div>
  );
}

export default App;
