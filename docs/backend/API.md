# Backend API Design

## Base Paths

- Timeline APIs: `/api/timeline`
- AI APIs: `/api/ai`

All endpoints allow CORS from any origin for local development.

## Timeline Endpoints

### GET /api/timeline/entities

Returns all entities with nested state machines and concurrent modes.

Response shape (simplified):

```
[
  {
    "id": 1,
    "name": "E1",
    "stateMachines": [
      {
        "id": 10,
        "entityId": 1,
        "name": "SM1",
        "startTime": "2026-01-02T10:00:00Z",
        "endTime": "2026-01-02T10:08:30Z",
        "concurrentModes": [
          {
            "id": 100,
            "stateMachineId": 10,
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

### GET /api/timeline/entities/{id}

Returns a single entity with nested state machines and concurrent modes.

### POST /api/timeline/entities

Request:

```
{ "name": "E9" }
```

Response: `EntityResponse` with nested SMs (initially empty).

### GET /api/timeline/state-machines/{id}

Returns a state machine with nested concurrent modes.

### POST /api/timeline/state-machines

Request:

```
{
  "entityId": 1,
  "name": "SM5",
  "startTime": "2026-01-02T10:30:00Z",
  "endTime": "2026-01-02T10:40:00Z"
}
```

### GET /api/timeline/concurrent-modes/{id}

Returns a single concurrent mode.

### POST /api/timeline/concurrent-modes

Request:

```
{
  "stateMachineId": 10,
  "name": "CM5",
  "startTime": "2026-01-02T10:31:00Z",
  "endTime": "2026-01-02T10:36:00Z"
}
```

## AI Endpoints

### POST /api/ai/chat

Request:

```
{
  "message": "Show me all entities",
  "sessionId": "optional-session-id"
}
```

Response:

```
{
  "response": "Here are all the entities...",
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
