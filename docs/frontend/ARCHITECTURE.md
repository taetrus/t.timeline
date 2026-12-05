# Frontend Architecture

## Overview

The frontend is a Vite-powered React + TypeScript single-page app. It renders a live timeline (the service graph), a timetable ledger for the selected EM and a collapsible AI assistant panel, under a top bar with the live feed controls. The app coordinates data from backend REST APIs, SSE live events, and AI-provided configuration overlays.

Entry points:

- `frontend/index.html`: Hosts the root container for React.
- `frontend/src/main.tsx`: Boots React and renders `App`.
- `frontend/src/App.tsx`: Top-level orchestration of data, live feed, and chat.

## High-Level Responsibilities

- Fetch and display timeline data from `/api/timeline/ems`.
- Subscribe to live SSE events and apply incremental updates.
- Send chat prompts to `/api/ai/chat` and render responses.
- Apply AI-provided display configuration to the timeline renderer.

## Runtime Flow

```
App mount
  -> fetch EMs via timelineApi.getAllEMs()
  -> fetch live status via liveApi.getStatus()
  -> connect SSE via useLiveFeed()
  -> render top bar (LiveControlPanel, Clock) + ConfigurableTimeline + TimetableLedger + ChatPanel

User sends chat
  -> timelineApi.chat(message, sessionId)
  -> append assistant response
  -> apply optional config (withoutBackendDefaults)
  -> reload EMs

Live event arrives
  -> handleLiveEvent(event)
  -> update EM/SM/CM state
  -> refresh live status
```

## Layout Structure

`App` renders a top bar above the work area:

- Top bar: wordmark, live controls, assistant view chip, model ID, clock.
- Work area: timeline (`ConfigurableTimeline`) and ledger (`TimetableLedger`).
- Right: assistant (`ChatPanel`), hidden or shown with the panel button or `/`. The choice is kept in `localStorage` (`timeline-chat-open`).

Below 1180px the ledger moves under the timeline. Below 820px everything stacks in one scrolling column. The breakpoints are in em, so they follow the user's font size (px values at the 16px default). See [STYLING.md](STYLING.md).
