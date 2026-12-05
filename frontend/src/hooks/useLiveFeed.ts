import { useEffect, useRef, useState } from 'react';
import { LiveEvent } from '../types';
import { liveApi } from '../api';

/** 'connecting' before the first open; 'lost' after an error until the next open. */
export type LiveConnection = 'connecting' | 'open' | 'lost';

interface UseLiveFeedOptions {
  enabled?: boolean;
  onReconnect?: () => void;
}

/**
 * Custom hook to connect to the live timeline SSE stream.
 * Handles connection, reconnection, and event parsing.
 */
export function useLiveFeed(
  onEvent: (event: LiveEvent) => void,
  options: UseLiveFeedOptions = {}
) {
  const { enabled = true, onReconnect } = options;

  // Use refs for callbacks to avoid reconnecting when they change
  const onEventRef = useRef(onEvent);
  const onReconnectRef = useRef(onReconnect);
  const eventSourceRef = useRef<EventSource | null>(null);
  const reconnectTimeoutRef = useRef<number | null>(null);
  const reconnectAttempts = useRef(0);
  const isConnectingRef = useRef(false);
  const [connection, setConnection] = useState<LiveConnection>('connecting');

  // Keep refs up to date
  useEffect(() => {
    onEventRef.current = onEvent;
  }, [onEvent]);

  useEffect(() => {
    onReconnectRef.current = onReconnect;
  }, [onReconnect]);

  useEffect(() => {
    if (!enabled) {
      // Close connection if disabled
      if (eventSourceRef.current) {
        console.log('Closing SSE connection (disabled)');
        eventSourceRef.current.close();
        eventSourceRef.current = null;
      }
      if (reconnectTimeoutRef.current) {
        clearTimeout(reconnectTimeoutRef.current);
        reconnectTimeoutRef.current = null;
      }
      isConnectingRef.current = false;
      return;
    }

    // Prevent multiple simultaneous connection attempts
    if (isConnectingRef.current || eventSourceRef.current) {
      return;
    }

    const connect = () => {
      if (eventSourceRef.current) {
        eventSourceRef.current.close();
      }

      isConnectingRef.current = true;
      console.log('Connecting to live feed SSE stream...');
      const eventSource = new EventSource(liveApi.streamUrl);
      eventSourceRef.current = eventSource;

      eventSource.onopen = () => {
        console.log('SSE connection established');
        reconnectAttempts.current = 0;
        isConnectingRef.current = false;
        setConnection('open');
      };

      eventSource.onmessage = (e) => {
        try {
          const event: LiveEvent = JSON.parse(e.data);
          onEventRef.current(event);
        } catch (err) {
          console.error('Failed to parse SSE event:', err, e.data);
        }
      };

      eventSource.onerror = () => {
        console.warn('SSE connection error, will attempt to reconnect...');
        eventSource.close();
        eventSourceRef.current = null;
        isConnectingRef.current = false;
        setConnection('lost');

        // Exponential backoff for reconnection
        const delay = Math.min(1000 * Math.pow(2, reconnectAttempts.current), 30000);
        reconnectAttempts.current++;

        reconnectTimeoutRef.current = window.setTimeout(() => {
          if (enabled) {
            console.log(`Attempting to reconnect (attempt ${reconnectAttempts.current})...`);
            connect();
            onReconnectRef.current?.();
          }
        }, delay);
      };
    };

    connect();

    return () => {
      if (eventSourceRef.current) {
        console.log('Closing SSE connection (cleanup)');
        eventSourceRef.current.close();
        eventSourceRef.current = null;
      }
      if (reconnectTimeoutRef.current) {
        clearTimeout(reconnectTimeoutRef.current);
        reconnectTimeoutRef.current = null;
      }
      isConnectingRef.current = false;
    };
  }, [enabled]); // Only depend on `enabled`, not on callbacks

  // State, not a ref read, so components re-render when the stream drops or returns
  return { connection, isConnected: connection === 'open' };
}
