# State and Data Flow

## Global State (App)

`App` manages all state that affects multiple components:

- `ems`: timeline data fetched from the backend.
- `loading` / `error`: request lifecycle flags.
- `chatMessages`: list of user and assistant messages.
- `chatSessionId`: server-provided session ID for multi-turn chat.
- `timelineConfig`: partial config overrides from AI responses.
- `liveStatus`: current status from the live generator (`null` until the first status arrives; the live controls show "Checking…" and stay disabled until then).
- `selection`: the selected EM, SM or CM (`{ kind, id }` or `null`), shared by the timeline, the ledger and chat name links.
- `modelId`: the current AI model, reported by `ModelSelector.onStatusChange`, shown in the top bar.
- `chatOpen`: whether the assistant panel shows; stored in `localStorage` as `timeline-chat-open`.

`useLiveFeed` returns `connection` (`connecting` | `open` | `lost`) as state. `App` shows a warning in the top bar while it is `lost`.

## AI Chat Flow

1. User submits a message via `ChatPanel`.
2. `App.handleSendMessage` sends the request to `/api/ai/chat`.
3. The server responds with:
   - `response`: assistant text.
   - `sessionId`: chat session token.
   - `config` (optional): timeline config overrides.
4. The response is appended to chat history.
5. If `config` is present, `withoutBackendDefaults` (`types.ts`) drops display values that only echo the backend's `DisplayConfig.defaults()`, and the rest is applied to the timeline. The top bar then shows the view chip.
6. EMs are refetched to reflect potential AI-driven changes.

## Live Feed Flow

1. `useLiveFeed` opens an `EventSource` to `/api/timeline/live/stream`.
2. Each `LiveEvent` payload is parsed and passed to `App`.
3. `App.handleLiveEvent` updates EM/SM/CM state incrementally.
4. `liveStatus` is refreshed from `/api/timeline/live/status`.
5. On disconnect, the hook reconnects with exponential backoff and reloads data.

```plantuml
@startuml
actor User
participant "LiveControlPanel" as UI
participant "liveApi" as Api
participant "LiveTimelineController" as Controller
participant "LiveTimelineGenerator" as Generator
participant "EventSource" as SSE
participant "App" as App

User -> UI: Start
UI -> Api: POST /api/timeline/live/start
Api -> Controller: start()
Controller -> Generator: start()
Generator -> SSE: LiveEvent JSON
SSE -> App: onmessage(event)
App -> App: update EM/SM/CM state
@enduml
```

## Timeline Config Merging

`ConfigurableTimeline` merges partial config overrides with defaults:

- `display`: sizes, colors, ticks.
- `features`: feature toggles like tooltips and markers.
- `filter`: EM/SM/CM/time range filters.
- `zoom`: scale and optional time range.
- `highlight`: highlight lists and dim opacity.

Partial overrides can target a single sub-object without resetting others.

## Timeline Rendering Pipeline

1. Filter EMs based on `FilterConfig`.
2. Choose the time domain: `zoom.timeRange` if the AI set one; otherwise the window switch (1m/5m/15m/1h follow now; All fits every item). Default: 1m while anything runs, All otherwise or when the AI set a highlight or filter.
3. Keep EMs with activity in the domain. While following now, sort running and scheduled EMs first.
4. Build tick marks from the time span and the pixel width.
5. Render SVG layers:
   - Sticky axis with tick labels and the now flag.
   - EM rows: name and phase (running, scheduled or completed time span).
   - SM bars and CM lines by phase (`phaseOf`): completed solid, running yellow to now then outlined, scheduled dashed.
   - Now-line and optional marker line.
6. Show the tooltip during mouse movement in the graph area.

## Error and Empty States

- `App` shows a loading state, an error state with Retry, and an empty state ("No EMs yet") with "Start live feed" and "Ask the assistant".
- `ConfigurableTimeline` shows "No EMs match this view" when the AI filter hides every EM, and a note when no EM has activity in the chosen window.
- `TimetableLedger` asks the operator to select an EM when none resolves.
