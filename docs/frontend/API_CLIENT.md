# API Client Design

File: `frontend/src/api.ts`

## Responsibilities

- Encapsulates HTTP calls to the backend.
- Normalizes AI chat responses to a consistent `ChatResult` shape.
- Exposes live feed controls and SSE stream URL.

## Base URL

`API_BASE_URL` is `/api`, which relies on Vite proxying in development and relative URLs in production.

## Timeline Methods

- `getAllEMs()`
  - `GET /api/timeline/ems`.
  - Returns `EM[]` including nested SMs and CMs.

## AI Methods

- `chat(message, sessionId?)`
  - `POST /api/ai/chat` with `{ message, sessionId }`.
  - Returns `{ response, sessionId, config }`.
  - `config` is optional and maps to `Partial<TimelineConfig>`.

- `clearChatSession(sessionId)`
  - `DELETE /api/ai/chat/session/{sessionId}`.
  - Used when the user clears chat history.

## Live Feed Methods

- `start()`
  - `POST /api/timeline/live/start`.
  - Returns `LiveStatus`.

- `stop()`
  - `POST /api/timeline/live/stop`.
  - Returns `LiveStatus`.

- `reset()`
  - `POST /api/timeline/live/reset`.
  - Returns `LiveStatus`.

- `getStatus()`
  - `GET /api/timeline/live/status`.
  - Returns `LiveStatus`.

- `setSpeed(multiplier)`
  - `PUT /api/timeline/live/speed?multiplier=10`.
  - Returns `LiveStatus`.

- `streamUrl`
  - `EventSource` URL: `/api/timeline/live/stream`.

## Error Handling

The API client passes errors to the caller. `App` handles errors by:

- Displaying an error state for initial load.
- Posting a generic failure response in the chat panel when AI calls fail.
