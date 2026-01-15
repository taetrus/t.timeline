# Component Design

## App

File: `frontend/src/App.tsx`

Responsibilities:

- Owns global UI state: EMs, loading/error flags, chat messages, session ID, live status, and timeline config.
- Fetches timeline data on mount and after AI or live events.
- Connects to SSE via `useLiveFeed`.
- Routes chat events to the API client and updates UI state.
- Applies AI-provided configuration to the timeline via `ConfigurableTimeline`.

Key behaviors:

- `handleSendMessage` appends a user message, sends it to the backend, then appends the assistant response.
- Live events update EM/SM/CM state incrementally without a full reload.
- A "Reset View" button appears when any config overrides are active.

## ConfigurableTimeline

File: `frontend/src/components/ConfigurableTimeline.tsx`

Responsibilities:

- Renders the timeline graph from entity data.
- Merges partial config overlays with `DEFAULT_TIMELINE_CONFIG`.
- Supports filtering, highlighting, zoom, tooltips, markers, and tick display.

Notable features:

- Filter layers:
  - `emIds`, `emNames`, `smIds`, `cmIds`, and `timeRange`.
- Zoom:
  - `zoom.level` scales the SVG width.
  - `zoom.timeRange` overrides min/max time bounds.
- Highlighting:
  - Elements are dimmed if highlight lists are non-empty.
- Tooltip and marker:
  - Tooltip follows the mouse and shows element context + time delta.
  - Double-click places a marker; single click or Escape clears it.

## LiveControlPanel

File: `frontend/src/components/LiveControlPanel.tsx`

Responsibilities:

- Exposes start/stop/reset controls for the live feed.
- Displays generator status (running, speed multiplier, generated EM count).
- Allows speed adjustment via slider.

## useLiveFeed

File: `frontend/src/hooks/useLiveFeed.ts`

Responsibilities:

- Manages the SSE connection to `/api/timeline/live/stream`.
- Parses `LiveEvent` payloads and forwards them to `App`.
- Handles reconnection with exponential backoff.

## TimelineGraph (legacy)

File: `frontend/src/components/TimelineGraph.tsx`

An earlier renderer without AI configuration support. It is retained but not used in `App` (the app uses `ConfigurableTimeline`).

## ChatPanel

File: `frontend/src/components/ChatPanel.tsx`

Responsibilities:

- Displays chat history and example prompts.
- Handles user input and submits messages to `App`.
- Provides "Clear" to reset chat history and session.
- Shows a typing animation while waiting for responses.

Interaction design:

- The component is UI-only; it delegates network work to `App`.
