import { useState, useEffect } from 'react';
import { timelineApi } from './api';
import { Entity, ChatMessage } from './types';
import DynamicTimeline from './components/DynamicTimeline';
import ChatPanel from './components/ChatPanel';
import './App.css';

function App() {
  const [entities, setEntities] = useState<Entity[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [chatMessages, setChatMessages] = useState<ChatMessage[]>([]);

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
      const response = await timelineApi.chat(message);
      const assistantMessage: ChatMessage = { role: 'assistant', content: response };
      setChatMessages((prev) => [...prev, assistantMessage]);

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

  return (
    <div className="app">
      <header className="app-header">
        <h1>Timeline Viewer</h1>
        <p>Hierarchical tracking with AI Assistant</p>
      </header>

      <div className="app-content">
        <div className="timeline-section">
          <h2>Timeline Graph</h2>
          <DynamicTimeline entities={entities} />
        </div>

        <div className="chat-section">
          <ChatPanel messages={chatMessages} onSendMessage={handleSendMessage} />
        </div>
      </div>
    </div>
  );
}

export default App;
