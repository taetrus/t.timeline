# Backend Architecture

## Layered Structure

The backend follows a Spring Boot layered architecture:

- **Controller layer**: REST endpoints for timeline data, live feed, AI chat, and MCP.
  - `TimelineController`, `LiveTimelineController`, `AIController`, `McpController`.
- **Service layer**: Business rules and transactional operations.
  - `TimelineService` validates time ranges and enforces EM/SM/CM constraints.
  - `LiveTimelineGenerator` produces live EM/SM/CM events and broadcasts SSE.
- **Repository layer**: Data access via Spring Data JPA.
  - Repositories use JPQL for time-based queries and overlap detection.
- **Domain layer**: JPA entities for timeline data.
  - Entities (`EM`, `SM`, `CM`, `S`) define table structures and local validations.

## Runtime Flow (High Level)

```
HTTP Request
  -> Controller
  -> Service (transaction boundary)
  -> Repository
  -> H2 database
  -> Response DTO
```

## Live Feed Runtime Flow

```plantuml
@startuml
actor User
participant "LiveControlPanel" as UI
participant "liveApi" as Api
participant "LiveTimelineController" as Controller
participant "LiveTimelineGenerator" as Generator
participant "TimelineService" as Service
database "H2" as DB
participant "SSE Stream" as SSE

User -> UI: Start
UI -> Api: POST /api/timeline/live/start
Api -> Controller: start()
Controller -> Generator: start()
Generator -> Service: createEM/SM/CM
Service -> DB: persist
Generator -> SSE: LiveEvent JSON
SSE -> UI: EventSource onmessage
@enduml
```

## AI Runtime Flow (Summary)

```
POST /api/ai/chat
  -> AIController
  -> TimelineAIService
     - build system + history + user messages
     - call ChatModel with tool callbacks
     - take the config that config tools recorded (ConfigCapture via ToolContext)
     - strip any CONFIG_START/CONFIG_END block from the reply
  -> response + optional TimelineConfigDTO
```

## Package Map

- `com.kk.timeline`
  - `TimelineApplication`: app bootstrap, enables scheduling.
- `com.kk.timeline.controller`
  - `TimelineController`, `LiveTimelineController`, `AIController`.
- `com.kk.timeline.service`
  - `TimelineService`.
- `com.kk.timeline.live`
  - `LiveTimelineGenerator`, `LiveEvent`, `LiveStatus`.
- `com.kk.timeline.repository`
  - `EMRepository`, `SMRepository`, `CMRepository`, `SRepository`.
- `com.kk.timeline.domain`
  - `EM`, `SM`, `CM`, `S`.
- `com.kk.timeline.ai`
  - `TimelineAIService`, `TimelineTools`, `TimelineConfigTools`, `AIResponseDTO`.
- `com.kk.timeline.dto`
  - `TimelineDTO`, `TimelineConfigDTO`.
- `com.kk.timeline.mcp`
  - `McpController`, `McpDispatcher`, `McpToolRegistry`, `McpPromptProvider`, `McpSchemas`.
- `com.kk.timeline.config`
  - `ChatClientConfiguration`, `RestClientConfig`, `OpenRouterHeaderInterceptor`,
    `OpenRouterHeadersProperties`, `JacksonConfig`, `DataInitializer`.

## Cross-Cutting Concerns

- **Timezone**: UTC enforced at JVM and Jackson levels for consistent Instant serialization.
- **Scheduling**: Enabled via `@EnableScheduling` for AI session cleanup.
- **Logging**: `Slf4j` used in services and tools for traceability.
- **CORS**: Timeline and AI controllers allow `*` origin for local dev; UI typically relies on the Vite proxy.
- **SSE**: `SseEmitter` streams live events to the UI.

## Startup and Seed Data

`DataInitializer` implements `CommandLineRunner` to seed H2 with repeatable demo data on startup:

- 8 EMs (EM1-EM8).
- 3-4 state machines per EM.
- 2-3 concurrent modes per EM.
- Time ranges are aligned to the current UTC date at 10:00 and vary by minutes/seconds.

Enable this with `app.data.init-sample-data=true`.
