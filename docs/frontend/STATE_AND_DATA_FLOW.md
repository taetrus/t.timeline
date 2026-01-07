# State and Data Flow

## Global State (App)

`App` manages all state that affects multiple components:

- `entities`: timeline data fetched from the backend.
- `loading` / `error`: request lifecycle flags.
- `chatMessages`: list of user and assistant messages.
- `chatSessionId`: server-provided session ID for multi-turn chat.
- `timelineConfig`: partial config overrides from AI responses.

## AI Chat Flow

1. User submits a message via `ChatPanel`.
2. `App.handleSendMessage` sends the request to `/api/ai/chat`.
3. The server responds with:
   - `response`: assistant text.
   - `sessionId`: chat session token.
   - `config` (optional): timeline config overrides.
4. The response is appended to chat history.
5. If `config` is present, it is applied to the timeline.
6. Entities are refetched to reflect potential AI-driven changes.

## Timeline Config Merging

`ConfigurableTimeline` merges partial config overrides with defaults:

- `display`: sizes, colors, ticks.
- `features`: feature toggles like tooltips and markers.
- `filter`: entity/SM/CM/time range filters.
- `zoom`: scale and optional time range.
- `highlight`: highlight lists and dim opacity.

Partial overrides can target a single sub-object without resetting others.

## Timeline Rendering Pipeline

1. Filter entities based on `FilterConfig`.
2. Compute min/max time bounds across visible SMs.
3. Optionally override bounds with `zoom.timeRange`.
4. Build tick marks based on total duration.
5. Render SVG layers:
   - Axis + tick marks.
   - Entity baselines and labels.
   - SM bars and CM bars.
   - Optional marker line.
6. Show tooltip during mouse movement in the graph area.

## Error and Empty States

- `App` shows a full-screen loading or error state before data is ready.
- `ConfigurableTimeline` displays ?No timeline data available? if no SMs are present.
