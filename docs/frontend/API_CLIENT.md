# API Client Design

File: `frontend/src/api.ts`

## Responsibilities

- Encapsulates HTTP calls to the backend.
- Normalizes AI chat responses to a consistent `ChatResult` shape.

## Base URL

`API_BASE_URL` is `/api`, which relies on Vite proxying in development and relative URLs in production.

## Methods

- `getAllEntities()`
  - `GET /api/timeline/entities`.
  - Returns `Entity[]` including nested state machines and concurrent modes.

- `chat(message, sessionId?)`
  - `POST /api/ai/chat` with `{ message, sessionId }`.
  - Returns `{ response, sessionId, config }`.
  - `config` is optional and maps to `Partial<TimelineConfig>`.

- `clearChatSession(sessionId)`
  - `DELETE /api/ai/chat/session/{sessionId}`.
  - Used when the user clears chat history.

## Error Handling

The API client passes errors to the caller. `App` handles errors by:

- Displaying an error state for initial load.
- Posting a generic failure response in the chat panel when AI calls fail.
