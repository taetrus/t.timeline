# Frontend Architecture

## Overview

The frontend is a Vite-powered React + TypeScript single-page app. It renders a timeline visualization alongside an AI chat panel. The app coordinates data from backend REST APIs and applies AI-provided configuration overlays to the timeline graph.

Entry points:

- `frontend/index.html`: Hosts the root container for React.
- `frontend/src/main.tsx`: Boots React and renders `App`.
- `frontend/src/App.tsx`: Top-level orchestration of data, AI chat, and layout.

## High-Level Responsibilities

- Fetch and display timeline data from `/api/timeline/entities`.
- Send chat prompts to `/api/ai/chat` and render responses.
- Apply AI-provided display configuration to the timeline renderer.
- Provide a focused, dark-themed UI with amber accents.

## Runtime Flow

```
App mount
  -> fetch entities via timelineApi.getAllEntities()
  -> render ConfigurableTimeline + ChatPanel

User sends chat
  -> timelineApi.chat(message, sessionId)
  -> append assistant response
  -> apply optional config
  -> reload entities (for AI-driven mutations)
```

## Layout Structure

`App` renders a two-column grid:

- Left: Timeline graph (`ConfigurableTimeline`).
- Right: AI chat panel (`ChatPanel`).

On smaller screens (max-width 1024px), the layout stacks timeline above chat.
