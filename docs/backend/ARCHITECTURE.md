# Backend Architecture

## Layered Structure

The backend follows a typical Spring Boot layered architecture:

- **Controller layer**: REST endpoints for timeline data and AI chat.
  - `TimelineController` and `AIController` map HTTP requests to service calls.
- **Service layer**: Business rules and transactional operations.
  - `TimelineService` validates time ranges and enforces entity/state-machine constraints.
- **Repository layer**: Data access via Spring Data JPA.
  - Repositories use JPQL for time-based queries and overlap detection.
- **Domain layer**: JPA entities for timeline data.
  - Entities (`E`, `SM`, `CM`, `S`) define table structures and local validations.

## Runtime Flow (High Level)

```
HTTP Request
  -> Controller
  -> Service (transaction boundary)
  -> Repository
  -> H2 database
  -> Response DTO
```

## AI Runtime Flow (Summary)

```
POST /api/ai/chat
  -> AIController
  -> TimelineAIService
     - build system + history + user messages
     - call ChatModel with tool callbacks
     - parse CONFIG_START/CONFIG_END
  -> response + optional TimelineConfigDTO
```

## Package Map

- `com.kk.timeline`
  - `TimelineApplication`: app bootstrap, enables scheduling.
- `com.kk.timeline.controller`
  - `TimelineController`, `AIController`.
- `com.kk.timeline.service`
  - `TimelineService`.
- `com.kk.timeline.repository`
  - `ERepository`, `SMRepository`, `CMRepository`, `SRepository`.
- `com.kk.timeline.domain`
  - `E`, `SM`, `CM`, `S`.
- `com.kk.timeline.ai`
  - `TimelineAIService`, `TimelineTools`, `TimelineConfigTools`, `ToolCallbackConfig`, `AIResponseDTO`.
- `com.kk.timeline.dto`
  - `TimelineDTO`, `TimelineConfigDTO`.
- `com.kk.timeline.config`
  - `ChatClientConfiguration`, `RestClientConfig`, `OpenRouterHeaderInterceptor`,
    `OpenRouterHeadersProperties`, `JacksonConfig`, `DataInitializer`.

## Cross-Cutting Concerns

- **Timezone**: UTC enforced at JVM and Jackson levels for consistent Instant serialization.
- **Scheduling**: Enabled via `@EnableScheduling` for session cleanup.
- **Logging**: `Slf4j` used in services and AI tools for traceability.
- **CORS**: Controllers allow `*` origin to simplify local dev.

## Startup and Seed Data

`DataInitializer` implements `CommandLineRunner` to seed H2 with repeatable demo data on startup:

- 8 entities (E1-E8).
- 3-4 state machines per entity.
- 2-3 concurrent modes per entity.
- Time ranges are aligned to the current UTC date at 10:00 and vary by minutes/seconds.

This data supports immediate UI and AI interaction without manual setup.
