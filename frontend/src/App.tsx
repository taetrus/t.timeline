import { useState, useEffect, useCallback } from 'react';
import { timelineApi, liveApi } from './api';
import { EM, SM, CM, ChatMessage, TimelineConfig, LiveStatus, LiveEvent } from './types';
import { useLiveFeed } from './hooks/useLiveFeed';
import ConfigurableTimeline from './components/ConfigurableTimeline';
import ChatPanel from './components/ChatPanel';
import LiveControlPanel from './components/LiveControlPanel';
import Clock from './components/Clock';
import './App.css';

function App() {
  const [ems, setEMs] = useState<EM[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [chatMessages, setChatMessages] = useState<ChatMessage[]>([]);
  const [timelineConfig, setTimelineConfig] = useState<Partial<TimelineConfig>>({});
  const [chatSessionId, setChatSessionId] = useState<string | undefined>(undefined);
  const [liveStatus, setLiveStatus] = useState<LiveStatus | null>(null);

  // Load initial data and live status
  useEffect(() => {
    loadEMs();
    loadLiveStatus();
  }, []);

  const loadEMs = async () => {
    try {
      setLoading(true);
      const data = await timelineApi.getAllEMs();
      setEMs(data);
      setError(null);
    } catch (err) {
      setError('Failed to load timeline data');
      console.error(err);
    } finally {
      setLoading(false);
    }
  };

  const loadLiveStatus = async () => {
    try {
      const status = await liveApi.getStatus();
      setLiveStatus(status);
    } catch (err) {
      console.error('Failed to load live status:', err);
    }
  };

  // Handle live events from SSE stream
  const handleLiveEvent = useCallback((event: LiveEvent) => {
    console.log('Live event received:', event.type, event.data);

    switch (event.type) {
      case 'EM_CREATED': {
        const newEM = event.data as EM;
        // Add new EM with empty sms array
        setEMs((prev) => [...prev, { ...newEM, sms: newEM.sms || [] }]);
        break;
      }

      case 'EM_UPDATED': {
        const updatedEM = event.data as EM;
        setEMs((prev) =>
          prev.map((em) =>
            em.id === updatedEM.id
              ? { ...em, ...updatedEM, sms: em.sms } // Preserve sms array
              : em
          )
        );
        break;
      }

      case 'SM_CREATED': {
        const newSM = event.data as SM;
        setEMs((prev) =>
          prev.map((em) =>
            em.id === newSM.emId
              ? { ...em, sms: [...em.sms, { ...newSM, cms: newSM.cms || [] }] }
              : em
          )
        );
        break;
      }

      case 'SM_UPDATED': {
        const updatedSM = event.data as SM;
        setEMs((prev) =>
          prev.map((em) =>
            em.id === updatedSM.emId
              ? {
                  ...em,
                  sms: em.sms.map((sm) =>
                    sm.id === updatedSM.id
                      ? { ...sm, ...updatedSM, cms: sm.cms } // Preserve cms array
                      : sm
                  ),
                }
              : em
          )
        );
        break;
      }

      case 'CM_CREATED': {
        const newCM = event.data as CM;
        setEMs((prev) =>
          prev.map((em) => ({
            ...em,
            sms: em.sms.map((sm) =>
              sm.id === newCM.smId ? { ...sm, cms: [...sm.cms, newCM] } : sm
            ),
          }))
        );
        break;
      }

      case 'CM_UPDATED': {
        const updatedCM = event.data as CM;
        setEMs((prev) =>
          prev.map((em) => ({
            ...em,
            sms: em.sms.map((sm) =>
              sm.id === updatedCM.smId
                ? {
                    ...sm,
                    cms: sm.cms.map((cm) =>
                      cm.id === updatedCM.id ? { ...cm, ...updatedCM } : cm
                    ),
                  }
                : sm
            ),
          }))
        );
        break;
      }

      case 'GENERATION_STARTED': {
        const data = event.data as { speedMultiplier?: number };
        setLiveStatus((prev) => ({
          ...(prev || {
            running: false,
            speedMultiplier: 10,
            generatedEMCount: 0,
            currentEMId: null,
            currentSMId: null,
            currentCMId: null,
          }),
          running: true,
          speedMultiplier: data?.speedMultiplier || prev?.speedMultiplier || 10,
        }));
        break;
      }

      case 'GENERATION_STOPPED': {
        setLiveStatus((prev) =>
          prev ? { ...prev, running: false } : null
        );
        break;
      }

      case 'GENERATION_RESET': {
        // Reload all EMs to get fresh data after reset
        loadEMs();
        setLiveStatus((prev) =>
          prev
            ? { ...prev, running: false, generatedEMCount: 0, currentEMId: null, currentSMId: null, currentCMId: null }
            : null
        );
        break;
      }
    }

    // Update status counts (the status object from events doesn't have full info)
    loadLiveStatus();
  }, []);

  // Connect to live feed SSE stream
  useLiveFeed(handleLiveEvent, {
    enabled: true,
    onReconnect: () => {
      // Reload data on reconnect to ensure sync
      loadEMs();
      loadLiveStatus();
    },
  });

  // Live control handlers
  const handleLiveStart = async () => {
    try {
      const status = await liveApi.start();
      setLiveStatus(status);
    } catch (err) {
      console.error('Failed to start live generation:', err);
    }
  };

  const handleLiveStop = async () => {
    try {
      const status = await liveApi.stop();
      setLiveStatus(status);
    } catch (err) {
      console.error('Failed to stop live generation:', err);
    }
  };

  const handleLiveReset = async () => {
    try {
      const status = await liveApi.reset();
      setLiveStatus(status);
      // Reload EMs to reflect deleted live data
      await loadEMs();
    } catch (err) {
      console.error('Failed to reset live generation:', err);
    }
  };

  const handleSpeedChange = async (speed: number) => {
    try {
      const status = await liveApi.setSpeed(speed);
      setLiveStatus(status);
    } catch (err) {
      console.error('Failed to set speed:', err);
    }
  };

  // Chat handlers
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

      // Reload EMs after AI interaction (might have created new data)
      await loadEMs();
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
    console.log('[DEBUG] handleClearChat called, current sessionId:', chatSessionId);
    if (chatSessionId) {
      try {
        await timelineApi.clearChatSession(chatSessionId);
        console.log('[DEBUG] Session cleared on server');
      } catch (err) {
        console.error('Failed to clear session on server:', err);
      }
    }
    setChatMessages([]);
    setChatSessionId(undefined);
    console.log('[DEBUG] handleClearChat complete, sessionId set to undefined');
  };

  const handleModelChange = async (modelId: string) => {
    console.log('Model changed to:', modelId);
    // Clear chat history when model changes
    await handleClearChat();
    // Add system message about model change
    setChatMessages([
      {
        role: 'assistant',
        content: `Switched to model: ${modelId}. Chat history cleared.`,
      },
    ]);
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
        <button onClick={loadEMs}>Retry</button>
      </div>
    );
  }

  const hasConfigChanges = Object.keys(timelineConfig).length > 0;

  return (
    <div className="app">
      <header className="app-header">
        <div className="header-left">
          <h1>Timeline Viewer</h1>
          <p>Hierarchical tracking with AI Assistant</p>
        </div>
        <div className="header-right">
          <Clock />
          {hasConfigChanges && (
            <button className="reset-config-btn" onClick={handleResetConfig}>
              Reset View
            </button>
          )}
        </div>
      </header>

      <div className="app-content">
        <div className="timeline-section">
          <div className="timeline-toolbar">
            <LiveControlPanel
              status={liveStatus}
              onStart={handleLiveStart}
              onStop={handleLiveStop}
              onReset={handleLiveReset}
              onSpeedChange={handleSpeedChange}
            />
            <div className="timeline-legend">
              <div className="legend-item">
                <div className="legend-color sm-color"></div>
                <span>SM</span>
              </div>
              <div className="legend-item">
                <div className="legend-color cm-color"></div>
                <span>CM</span>
              </div>
            </div>
          </div>
          <ConfigurableTimeline ems={ems} config={timelineConfig} />
        </div>

        <div className="chat-section">
          <ChatPanel
            messages={chatMessages}
            onSendMessage={handleSendMessage}
            onClearChat={handleClearChat}
            onModelChange={handleModelChange}
          />
        </div>
      </div>
    </div>
  );
}

export default App;
