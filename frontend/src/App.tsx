import { useState, useEffect, useCallback, useMemo, useRef } from 'react';
import { MessageSquare, RotateCcw, WifiOff, Play } from 'lucide-react';
import { timelineApi, liveApi } from './api';
import { EM, SM, CM, ChatMessage, TimelineConfig, LiveStatus, LiveEvent, Selection, ModelStatus, withoutBackendDefaults } from './types';
import { useLiveFeed } from './hooks/useLiveFeed';
import ConfigurableTimeline from './components/ConfigurableTimeline';
import TimetableLedger from './components/TimetableLedger';
import ChatPanel from './components/ChatPanel';
import LiveControlPanel from './components/LiveControlPanel';
import Clock from './components/Clock';
import './App.css';

const CHAT_OPEN_KEY = 'timeline-chat-open';

/** Plain-language list of what the AI changed in the view, e.g. "filter, zoom". */
const describeConfig = (config: Partial<TimelineConfig>): string => {
  const parts: string[] = [];
  const f = config.filter;
  if (f && (f.emIds?.length || f.smIds?.length || f.cmIds?.length || f.emNames?.length || f.timeRange)) parts.push('filter');
  const z = config.zoom;
  if (z && ((z.level && z.level !== 1) || z.timeRange || z.centerTime)) parts.push('zoom');
  const h = config.highlight;
  if (h && (h.emIds?.length || h.smIds?.length || h.cmIds?.length)) parts.push('highlight');
  // `features` comes with every config tool reply, so only explicit display values count
  if (config.display) parts.push('display');
  return parts.length > 0 ? parts.join(', ') : 'display';
};

function App() {
  const [ems, setEMs] = useState<EM[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [chatMessages, setChatMessages] = useState<ChatMessage[]>([]);
  const [timelineConfig, setTimelineConfig] = useState<Partial<TimelineConfig>>({});
  const [chatSessionId, setChatSessionId] = useState<string | undefined>(undefined);
  const [liveStatus, setLiveStatus] = useState<LiveStatus | null>(null);
  const [selection, setSelection] = useState<Selection>(null);
  const [modelId, setModelId] = useState<string | null>(null);
  const [chatOpen, setChatOpen] = useState<boolean>(() => localStorage.getItem(CHAT_OPEN_KEY) !== 'false');
  const chatInputRef = useRef<HTMLTextAreaElement>(null);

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
  const { connection } = useLiveFeed(handleLiveEvent, {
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
        setTimelineConfig(withoutBackendDefaults(result.config));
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

  const handleModelChange = async (modelId: string) => {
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

  // Name → item, so names in chat replies can select their item (names are what operators use)
  const nameIndex = useMemo(() => {
    const map = new Map<string, Selection>();
    for (const em of ems) {
      map.set(em.name, { kind: 'em', id: em.id });
      for (const sm of em.sms) {
        map.set(sm.name, { kind: 'sm', id: sm.id });
        for (const cm of sm.cms) map.set(cm.name, { kind: 'cm', id: cm.id });
      }
    }
    return map;
  }, [ems]);
  const knownNames = useMemo(() => new Set(nameIndex.keys()), [nameIndex]);

  const openChat = useCallback((focus: boolean) => {
    setChatOpen(true);
    localStorage.setItem(CHAT_OPEN_KEY, 'true');
    if (focus) requestAnimationFrame(() => chatInputRef.current?.focus());
  }, []);

  const closeChat = () => {
    setChatOpen(false);
    localStorage.setItem(CHAT_OPEN_KEY, 'false');
  };

  // "/" opens the assistant and focuses its input, unless the operator is typing elsewhere
  useEffect(() => {
    const onKey = (e: KeyboardEvent) => {
      if (e.key !== '/' || e.metaKey || e.ctrlKey || e.altKey) return;
      const t = e.target as HTMLElement;
      if (t.closest('input, textarea, select, [contenteditable="true"]')) return;
      e.preventDefault();
      openChat(true);
    };
    window.addEventListener('keydown', onKey);
    return () => window.removeEventListener('keydown', onKey);
  }, [openChat]);

  const handleModelStatus = useCallback((status: ModelStatus) => setModelId(status.currentModel), []);

  const hasConfigChanges = Object.keys(timelineConfig).length > 0;

  const renderWork = () => {
    if (loading) {
      return (
        <div className="app-state" role="status">
          <p className="app-state-title">Loading timeline…</p>
        </div>
      );
    }
    if (error) {
      return (
        <div className="app-state" role="alert">
          <p className="app-state-title">Could not load the timeline</p>
          <p className="app-state-text">The backend did not answer. Check that it runs on port 8080, then try again.</p>
          <button className="btn" onClick={loadEMs}>
            <RotateCcw aria-hidden="true" />
            Retry
          </button>
        </div>
      );
    }
    if (ems.length === 0) {
      return (
        <div className="app-state">
          <p className="app-state-title">No EMs yet</p>
          <p className="app-state-text">
            {connection === 'lost'
              ? 'The live connection is down. EMs appear here when it reconnects.'
              : liveStatus?.running
              ? 'The live feed is running. The first EM appears in a moment.'
              : 'Start the live feed to generate EMs, SMs and CMs in real time, or ask the assistant to create one.'}
          </p>
          <div className="app-state-actions">
            {/* Offer Start only when the feed is known to be stopped */}
            {liveStatus?.running === false && connection !== 'lost' && (
              <button className="btn btn-primary" onClick={handleLiveStart}>
                <Play aria-hidden="true" />
                Start live feed
              </button>
            )}
            <button className="btn" onClick={() => openChat(true)}>
              <MessageSquare aria-hidden="true" />
              Ask the assistant
            </button>
          </div>
        </div>
      );
    }
    return (
      <>
        <div className="app-timeline">
          <ConfigurableTimeline ems={ems} config={timelineConfig} selection={selection} onSelect={setSelection} />
        </div>
        <TimetableLedger ems={ems} selection={selection} onSelect={setSelection} />
      </>
    );
  };

  return (
    <div className={`app${chatOpen ? ' chat-open' : ''}`}>
      <header className="app-bar">
        <h1 className="app-wordmark">Timeline Viewer</h1>

        <LiveControlPanel
          status={liveStatus}
          onStart={handleLiveStart}
          onStop={handleLiveStop}
          onReset={handleLiveReset}
          onSpeedChange={handleSpeedChange}
          offline={connection === 'lost' || !!error}
        />

        {connection === 'lost' && (
          <span className="app-offline" role="status">
            <WifiOff aria-hidden="true" />
            Live connection lost, reconnecting
          </span>
        )}

        <span className="app-bar-spacer" />

        {hasConfigChanges && (
          <div className="app-view-chip" role="status">
            <span>
              View set by assistant: <strong>{describeConfig(timelineConfig)}</strong>
            </span>
            <button className="btn btn-quiet" onClick={handleResetConfig}>
              <RotateCcw aria-hidden="true" />
              Reset view
            </button>
          </div>
        )}

        {modelId && (
          <button className="app-model data" onClick={() => openChat(false)} title={`AI model: ${modelId}. Change it in the assistant panel.`}>
            {modelId}
          </button>
        )}

        <Clock />

        {!chatOpen && (
          <button className="btn" onClick={() => openChat(true)} title="Show assistant (/)">
            <MessageSquare aria-hidden="true" />
            Assistant
          </button>
        )}
      </header>

      <main className="app-work">{renderWork()}</main>

      {chatOpen && (
        <div className="app-chat">
          <ChatPanel
            messages={chatMessages}
            onSendMessage={handleSendMessage}
            onClearChat={handleClearChat}
            onModelChange={handleModelChange}
            onModelStatus={handleModelStatus}
            knownNames={knownNames}
            onNameClick={(name) => setSelection(nameIndex.get(name) ?? null)}
            onCollapse={closeChat}
            inputRef={chatInputRef}
          />
        </div>
      )}
    </div>
  );
}

export default App;
