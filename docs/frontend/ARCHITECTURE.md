# Frontend Architecture

## Overview

The frontend is a Vite-powered React + TypeScript single-page app. It renders a timeline visualization alongside an AI chat panel and a live feed control panel. The app coordinates data from backend REST APIs, SSE live events, and AI-provided configuration overlays.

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
  -> render ConfigurableTimeline + LiveControlPanel + ChatPanel

User sends chat
  -> timelineApi.chat(message, sessionId)
  -> append assistant response
  -> apply optional config
  -> reload EMs

Live event arrives
  -> handleLiveEvent(event)
  -> update EM/SM/CM state
  -> refresh live status
```

## Layout Structure

`App` renders a two-column grid:

- Left: Live Feed panel + timeline graph (`ConfigurableTimeline`).
- Right: AI chat panel (`ChatPanel`).

On smaller screens (max-width 1024px), the layout stacks timeline above chat.
