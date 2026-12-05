# Backend API Design

## Base Paths

- Timeline APIs: `/api/timeline`
- Live feed APIs: `/api/timeline/live`
- AI APIs: `/api/ai`
- MCP JSON-RPC: `/mcp`

All endpoints allow CORS from any origin for local development.

## Timeline Endpoints

### GET /api/timeline/ems

Returns all EMs with nested SMs and CMs.

Response shape (simplified):

```
[
  {
    "id": 1,
    "name": "EM1",
    "sms": [
      {
        "id": 10,
        "emId": 1,
        "name": "SM1",
        "startTime": "2026-01-02T10:00:00Z",
        "endTime": "2026-01-02T10:08:30Z",
        "cms": [
          {
            "id": 100,
            "smId": 10,
            "name": "CM1",
            "startTime": "2026-01-02T10:01:00Z",
            "endTime": "2026-01-02T10:06:00Z"
          }
        ]
      }
    ]
  }
]
```

### GET /api/timeline/ems/{id}

Returns a single EM with nested SMs and CMs.

### POST /api/timeline/ems

Request:

```
{ "name": "EM9" }
```

Response: `EMResponse` with nested SMs (initially empty).

### GET /api/timeline/sms/{id}

Returns a state machine with nested concurrent modes.

### POST /api/timeline/sms

Request:

```
{
  "emId": 1,
  "name": "SM5",
  "startTime": "2026-01-02T10:30:00Z",
  "endTime": "2026-01-02T10:40:00Z"
}
```

### GET /api/timeline/cms/{id}

Returns a single concurrent mode.

### POST /api/timeline/cms

Request:

```
{
  "smId": 10,
  "name": "CM5",
  "startTime": "2026-01-02T10:31:00Z",
  "endTime": "2026-01-02T10:36:00Z"
}
```

## Live Feed Endpoints

### GET /api/timeline/live/stream

Server-Sent Events (SSE) stream of live timeline events. Each message is a `LiveEvent`:

```
{"type":"SM_CREATED","data":{"id":12,"emId":3,"name":"SM12","startTime":"2026-01-02T10:00:00Z","endTime":"2026-01-02T10:07:00Z","cms":[]}}
```

Event types:

- `EM_CREATED`, `EM_UPDATED`
- `SM_CREATED`, `SM_UPDATED`
- `CM_CREATED`, `CM_UPDATED`
- `GENERATION_STARTED`, `GENERATION_STOPPED`, `GENERATION_RESET`

### POST /api/timeline/live/start

Starts live data generation. Returns `LiveStatus`.

### POST /api/timeline/live/stop

Stops live data generation. Returns `LiveStatus`.

### POST /api/timeline/live/reset

Stops generation and deletes live-generated EMs. Returns `LiveStatus`.

### GET /api/timeline/live/status

Returns current generator status.

```
{
  "running": true,
  "speedMultiplier": 10.0,
  "generatedEMCount": 3,
  "currentEMId": 12,
  "currentSMId": 18,
  "currentCMId": 42
}
```

### PUT /api/timeline/live/speed?multiplier=10

Updates the speed multiplier (1-100). Returns `LiveStatus`.

## AI Endpoints

### POST /api/ai/chat

Request:

```
{
  "message": "Show me all EMs",
  "sessionId": "optional-session-id"
}
```

Response:

```
{
  "response": "Here are all the EMs...",
  "sessionId": "abc-123",
  "config": null
}
```

If the model applies a visualization configuration, `config` contains a `TimelineConfigDTO` object.

### DELETE /api/ai/chat/session/{sessionId}

Clears stored history for a session.

## DTO Notes

- Timeline DTOs are defined in `src/main/java/com/kk/timeline/dto/TimelineDTO.java`.
- `Instant` values are serialized as ISO-8601 strings in UTC.
- The AI response DTO embeds `TimelineConfigDTO` when present.
