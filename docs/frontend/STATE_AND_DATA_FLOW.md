# State and Data Flow

## Global State (App)

`App` manages all state that affects multiple components:

- `ems`: timeline data fetched from the backend.
- `loading` / `error`: request lifecycle flags.
- `chatMessages`: list of user and assistant messages.
- `chatSessionId`: server-provided session ID for multi-turn chat.
- `timelineConfig`: partial config overrides from AI responses.
- `liveStatus`: current status from the live generator.

## AI Chat Flow

1. User submits a message via `ChatPanel`.
2. `App.handleSendMessage` sends the request to `/api/ai/chat`.
3. The server responds with:
   - `response`: assistant text.
   - `sessionId`: chat session token.
   - `config` (optional): timeline config overrides.
4. The response is appended to chat history.
5. If `config` is present, it is applied to the timeline.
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
2. Compute min/max time bounds across visible SMs.
3. Optionally override bounds with `zoom.timeRange`.
4. Build tick marks based on total duration.
5. Render SVG layers:
   - Axis + tick marks.
   - EM baselines and labels.
   - SM bars and CM bars.
   - Optional marker line.
6. Show tooltip during mouse movement in the graph area.

## Error and Empty States

- `App` shows a full-screen loading or error state before data is ready.
- `ConfigurableTimeline` displays "No timeline data available" if no SMs are present.
