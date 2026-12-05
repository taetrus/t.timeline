# Timeline Viewer -- Architecture and Design

Comprehensive design documentation for the Timeline Viewer application.
Covers every layer from domain model to frontend rendering, with PlantUML diagrams throughout.

**Version**: 1.0
**Last Updated**: 2026-02-07
**Stack**: Spring Boot 3.5.9 | Spring AI 1.1.2 | Java 21 | React 18 | TypeScript 5 | Vite 5 | H2

---

## Table of Contents

1. [System Overview](#1-system-overview)
2. [Domain Model](#2-domain-model)
3. [Backend Architecture](#3-backend-architecture)
4. [REST API Design](#4-rest-api-design)
5. [Validation and Business Rules](#5-validation-and-business-rules)
6. [AI Integration Architecture](#6-ai-integration-architecture)
7. [MCP Server Architecture](#7-mcp-server-architecture)
8. [Live Timeline Generation](#8-live-timeline-generation)
9. [Speech-to-Text Integration](#9-speech-to-text-integration)
10. [Frontend Architecture](#10-frontend-architecture)
11. [Configuration Architecture](#11-configuration-architecture)
12. [Data Transfer Objects](#12-data-transfer-objects)
13. [Error Handling](#13-error-handling)
14. [Known Issues and Technical Debt](#14-known-issues-and-technical-debt)

---

## 1. System Overview

Timeline Viewer is an AI-powered hierarchical state machine tracking system. It visualizes
time-bound intervals in a parent-child hierarchy (EM > SM > CM) and allows natural language
queries and mutations via LLM-based function calling.

### Technology Stack

| Layer | Technology | Version |
|-------|-----------|---------|
| Backend Framework | Spring Boot | 3.5.9 |
| AI Framework | Spring AI (OpenAI-compatible) | 1.1.2 |
| Language | Java | 21 |
| Database | H2 (in-memory) | Runtime |
| ORM | Spring Data JPA / Hibernate | Via Boot |
| Frontend Framework | React | 18 |
| Frontend Language | TypeScript | 5 |
| Build Tool (FE) | Vite | 5 |
| HTTP Client | Axios | 1.6.5 |
| AI Providers | OpenRouter / LMStudio | External |
| Speech | Whisper (OpenAI-compatible) | External |

### PlantUML Diagram 1: System Context

```plantuml
@startuml system_context
!theme plain
skinparam componentStyle rectangle

title System Context Diagram

actor "User" as user

rectangle "Timeline Viewer" {
  component "React Frontend\n(Port 3000)" as frontend
  component "Spring Boot Backend\n(Port 8080)" as backend
  database "H2 In-Memory\nDatabase" as db
}

cloud "External Services" {
  component "OpenRouter API\n(openrouter.ai)" as openrouter
  component "LMStudio\n(localhost:1234)" as lmstudio
  component "Whisper Server\n(localhost:8000)" as whisper
}

rectangle "MCP Clients" {
  component "Claude Desktop\nor other MCP Client" as mcp_client
}

user --> frontend : HTTPS\n(port 3000)
frontend --> backend : REST + SSE\n(proxy /api → :8080)
backend --> db : JDBC\n(in-process)
backend --> openrouter : HTTPS\n(chat completions)
backend --> lmstudio : HTTP\n(chat completions)
backend --> whisper : HTTP\n(audio transcription)
mcp_client --> backend : SSE + JSON-RPC\n(/sse, /mcp/message)
@enduml
```

---

## 2. Domain Model

The system tracks hierarchical time-bound intervals using three entity types:

- **EM** (top-level object): A tracked entity with optional time bounds
- **SM** (state machine): Non-overlapping time intervals belonging to an EM
- **CM** (concurrent mode): Nested intervals within SMs that may extend beyond parent boundaries

### Business Rules

| Rule | Description |
|------|-------------|
| SM non-overlap | Multiple SMs within one EM cannot overlap in time |
| SM contiguity | SMs should be contiguous (SM2 starts where SM1 ends) |
| SM interval semantics | `[startTime, endTime)` -- inclusive start, exclusive end |
| CM start constraint | CM must start at or after parent SM's start time |
| CM extension allowed | CMs MAY extend beyond parent SM's end time (~30% do) |
| CM non-overlap | At most one CM active at any instant per SM |
| EM auto-expand | EM bounds auto-expand when SMs are added/updated |
| EM auto-shrink | EM bounds recalculate when SMs are deleted |
| Time precision | Seconds (ISO-8601: `2024-01-01T10:00:00Z`) |
| Time type | `java.time.Instant` (UTC) |
| JPA validation | `@PrePersist/@PreUpdate` ensures `startTime < endTime` on SM and CM |

### PlantUML Diagram 2: Domain Class Diagram

```plantuml
@startuml domain_classes
!theme plain
skinparam classAttributeIconSize 0

title Domain Model Class Diagram

class EM <<@Entity>> {
  - id : Long <<@Id, @GeneratedValue>>
  - name : String <<unique, not null>>
  - startTime : Instant <<nullable>>
  - endTime : Instant <<nullable>>
  --
  + EM(name)
  + EM(name, startTime, endTime)
}
note right of EM
  Table: **ems**
  startTime/endTime are nullable
  (auto-calculated from SMs)
end note

class SM <<@Entity>> {
  - id : Long <<@Id, @GeneratedValue>>
  - emId : Long <<FK, not null>>
  - name : String <<not null>>
  - startTime : Instant <<not null>>
  - endTime : Instant <<not null>>
  --
  + SM(emId, startTime, endTime, name)
  + contains(Instant) : boolean
  + overlaps(Instant, Instant) : boolean
  - validate() <<@PrePersist, @PreUpdate>>
}
note right of SM
  Table: **sms**
  Index: idx_sm_em_time(em_id, start_time, end_time)
  Interval semantics: [start, end)
end note

class CM <<@Entity>> {
  - id : Long <<@Id, @GeneratedValue>>
  - smId : Long <<FK, not null>>
  - name : String <<not null>>
  - startTime : Instant <<not null>>
  - endTime : Instant <<not null>>
  --
  + CM(smId, startTime, endTime, name)
  + contains(Instant) : boolean
  + overlaps(Instant, Instant) : boolean
  + isFullyContainedIn(SM) : boolean
  - validate() <<@PrePersist, @PreUpdate>>
}
note right of CM
  Table: **cms**
  Index: idx_cm_sm_time(sm_id, start_time, end_time)
  May extend beyond parent SM endTime
end note

class S <<@Entity>> {
  - id : Long <<@Id, @GeneratedValue>>
  - smId : Long <<FK, not null>>
  - timestamp : Instant <<not null>>
  - r, p, w, pa : Double <<not null>>
  - peakCapacity : Double <<not null>>
  - type : SensorType <<enum>>
}

EM "1" -- "*" SM : emId
SM "1" -- "*" CM : smId
SM "1" -- "*" S : smId

@enduml
```

### PlantUML Diagram 3: Entity Relationship Diagram

```plantuml
@startuml er_diagram
!theme plain

title Database Schema (H2)

entity "ems" {
  * **id** : BIGINT <<PK, IDENTITY>>
  --
  * name : VARCHAR <<UNIQUE, NOT NULL>>
  startTime : TIMESTAMP
  endTime : TIMESTAMP
}

entity "sms" {
  * **id** : BIGINT <<PK, IDENTITY>>
  --
  * em_id : BIGINT <<FK>>
  * name : VARCHAR <<NOT NULL>>
  * start_time : TIMESTAMP <<NOT NULL>>
  * end_time : TIMESTAMP <<NOT NULL>>
  --
  <<INDEX>> idx_sm_em_time(em_id, start_time, end_time)
}

entity "cms" {
  * **id** : BIGINT <<PK, IDENTITY>>
  --
  * sm_id : BIGINT <<FK>>
  * name : VARCHAR <<NOT NULL>>
  * start_time : TIMESTAMP <<NOT NULL>>
  * end_time : TIMESTAMP <<NOT NULL>>
  --
  <<INDEX>> idx_cm_sm_time(sm_id, start_time, end_time)
}

entity "sensors" {
  * **id** : BIGINT <<PK, IDENTITY>>
  --
  * sm_id : BIGINT <<FK>>
  * timestamp : TIMESTAMP <<NOT NULL>>
  * r, p, w, pa : DOUBLE <<NOT NULL>>
  * peak_capacity : DOUBLE <<NOT NULL>>
  * type : VARCHAR <<NOT NULL>>
  --
  <<INDEX>> idx_s_sm_timestamp(sm_id, timestamp)
  <<INDEX>> idx_s_timestamp(timestamp)
}

ems ||--o{ sms : "em_id"
sms ||--o{ cms : "sm_id"
sms ||--o{ sensors : "sm_id"

@enduml
```

---

## 3. Backend Architecture

The backend follows a standard Spring layered architecture with additional AI and MCP layers.

### Package Layout

```
com.kk.timeline/
├── TimelineApplication.java        # @SpringBootApplication, @EnableScheduling
├── domain/                          # JPA entities (EM, SM, CM, S)
├── repository/                      # Spring Data JPA repositories
├── service/                         # Business logic (TimelineService, SpeechService, ModelService)
├── controller/                      # REST controllers (5 controllers)
├── ai/                              # AI integration (TimelineAIService, TimelineTools, TimelineConfigTools)
├── mcp/                             # MCP server (McpServerConfiguration, resources, prompts)
├── live/                            # Live generation (LiveTimelineGenerator, LiveTimelineController)
├── dto/                             # DTOs (Timeline, AI, Config, Speech, Model)
└── config/                          # Configuration (ChatClient, Jackson, DataInitializer, etc.)
```

### PlantUML Diagram 4: Backend Component Diagram

```plantuml
@startuml backend_components
!theme plain
skinparam componentStyle rectangle

title Backend Component Architecture

package "Controllers" {
  [TimelineController\n/api/timeline] as tc
  [AIController\n/api/ai] as ac
  [LiveTimelineController\n/api/timeline/live] as ltc
  [SpeechController\n/api/speech] as sc
  [ModelController\n/api/models] as mc
}

package "Services" {
  [TimelineService] as ts
  [TimelineAIService] as ais
  [SpeechService] as ss
  [ModelService] as ms
}

package "AI Tools" {
  [TimelineTools\n(30 tools)] as tt
  [TimelineConfigTools\n(7 tools)] as tct
}

package "MCP Server" {
  [McpServerConfiguration] as msc
  [TimelineMcpResources\n(12 resources)] as tmr
  [TimelineMcpPrompts\n(8 prompts)] as tmp
}

package "Live Generation" {
  [LiveTimelineGenerator] as ltg
}

package "Repositories" {
  [EMRepository] as er
  [SMRepository] as sr
  [CMRepository] as cr
}

database "H2" as db

tc --> ts
ac --> ais
ltc --> ltg
sc --> ss
mc --> ms

ais --> ts : tool callbacks
ais --> ms : model selection
tt --> ts
tct ..> ts : reads data

ltg --> ts : creates data
ltg --> ltc : SSE events

msc --> tt : registers tools
msc --> tct : registers tools
msc --> tmr : registers resources
msc --> tmp : registers prompts

ts --> er
ts --> sr
ts --> cr

er --> db
sr --> db
cr --> db

@enduml
```

### PlantUML Diagram 5: Controller Class Diagram

```plantuml
@startuml controller_classes
!theme plain
skinparam classAttributeIconSize 0

title REST Controllers

class TimelineController <<@RestController>> {
  <<@RequestMapping("/api/timeline")>>
  --
  + getAllEMs() : List<EMResponse> <<GET /ems>>
  + getEMById(id) : EMResponse <<GET /ems/{id}>>
  + createEM(request) : EMResponse <<POST /ems>>
  + getSMById(id) : SMResponse <<GET /sms/{id}>>
  + createSM(request) : SMResponse <<POST /sms>>
  + getCMById(id) : CMResponse <<GET /cms/{id}>>
  + createCM(request) : CMResponse <<POST /cms>>
}

class AIController <<@RestController>> {
  <<@RequestMapping("/api/ai")>>
  --
  + chat(ChatRequest) : ChatResponse <<POST /chat>>
  + clearSession(sessionId) : void <<DELETE /chat/session/{id}>>
}

class LiveTimelineController <<@RestController>> {
  <<@RequestMapping("/api/timeline/live")>>
  --
  + stream() : SseEmitter <<GET /stream>>
  + start() : LiveStatus <<POST /start>>
  + stop() : LiveStatus <<POST /stop>>
  + reset() : LiveStatus <<POST /reset>>
  + status() : LiveStatus <<GET /status>>
  + setSpeed(multiplier) : LiveStatus <<PUT /speed>>
}

class SpeechController <<@RestController>> {
  <<@RequestMapping("/api/speech")>>
  --
  + transcribe(file, language) : TranscriptionResponse <<POST /transcribe>>
  + health() : HealthResponse <<GET /health>>
}

class ModelController <<@RestController>> {
  <<@RequestMapping("/api/models")>>
  --
  + getStatus() : ModelStatus <<GET />>
  + getAvailableModels() : List<AvailableModel> <<GET /available>>
  + selectModel(request) : ModelStatus <<POST /select>>
  + refreshModels() : ModelStatus <<POST /refresh>>
}

@enduml
```

---

## 4. REST API Design

### Endpoint Reference

#### Timeline CRUD (`/api/timeline`)

| Method | Path | Request Body | Response |
|--------|------|-------------|----------|
| GET | `/ems` | -- | `List<EMResponse>` (nested SMs, CMs) |
| GET | `/ems/{id}` | -- | `EMResponse` |
| POST | `/ems` | `{ "name": "EM9" }` | `EMResponse` |
| GET | `/sms/{id}` | -- | `SMResponse` |
| POST | `/sms` | `{ "emId": 1, "name": "SM1", "startTime": "...", "endTime": "..." }` | `SMResponse` |
| GET | `/cms/{id}` | -- | `CMResponse` |
| POST | `/cms` | `{ "smId": 1, "name": "CM1", "startTime": "...", "endTime": "..." }` | `CMResponse` |

#### Live Feed (`/api/timeline/live`)

| Method | Path | Description |
|--------|------|-------------|
| GET | `/stream` | SSE stream (text/event-stream) |
| POST | `/start` | Start generation |
| POST | `/stop` | Stop generation |
| POST | `/reset` | Stop + delete all live data |
| GET | `/status` | Current LiveStatus |
| PUT | `/speed?multiplier=10` | Set time compression |

#### AI Chat (`/api/ai`)

| Method | Path | Request Body | Response |
|--------|------|-------------|----------|
| POST | `/chat` | `{ "message": "...", "sessionId": "..." }` | `{ "response": "...", "sessionId": "...", "config": {...} }` |
| DELETE | `/chat/session/{id}` | -- | 200 OK |

#### Speech (`/api/speech`)

| Method | Path | Request | Response |
|--------|------|---------|----------|
| POST | `/transcribe` | Multipart: `file` (audio), `language` (optional) | `{ "text": "...", "success": true }` |
| GET | `/health` | -- | `{ "available": true, "message": "OK" }` |

#### Models (`/api/models`)

| Method | Path | Description |
|--------|------|-------------|
| GET | `/` | Current model + provider + available models |
| GET | `/available` | List of available models |
| POST | `/select` | `{ "modelId": "..." }` |
| POST | `/refresh` | Refresh model cache |

### PlantUML Diagram 6: Timeline CRUD Sequence

```plantuml
@startuml crud_sequence
!theme plain

title Create SM -- Request Flow

actor User
participant "React Frontend" as FE
participant "TimelineController" as TC
participant "TimelineService" as TS
participant "SMRepository" as SR
participant "EMRepository" as ER
database "H2" as DB

User -> FE : Create SM form submit
FE -> TC : POST /api/timeline/sms\n{ emId, name, startTime, endTime }
TC -> TS : createSM(emId, name, start, end)

TS -> ER : findById(emId)
ER -> DB : SELECT * FROM ems WHERE id=?
DB --> ER : EM record
ER --> TS : EM entity

TS -> SR : findOverlappingSMs(emId, start, end)
SR -> DB : SELECT * FROM sms WHERE\nem_id=? AND start_time<? AND end_time>?
DB --> SR : [] (no overlaps)
SR --> TS : empty list

TS -> TS : validateAndExpandEMBounds(em, start, end)
TS -> ER : save(em) [if bounds changed]

TS -> SR : save(new SM)
SR -> DB : INSERT INTO sms(...)
DB --> SR : SM with generated ID
SR --> TS : saved SM

TS --> TC : SM entity
TC --> FE : 200 OK { SMResponse }
FE --> User : Timeline updated

@enduml
```

---

## 5. Validation and Business Rules

### SM Creation Validation

When creating a new SM, the service validates:
1. Parent EM exists
2. No overlapping SMs exist for the same EM
3. EM time bounds are expanded if the new SM extends them

### PlantUML Diagram 7: SM Validation Activity

```plantuml
@startuml sm_validation
!theme plain

title SM Creation Validation Flow

start

:Receive createSM(emId, name, startTime, endTime);

:Find EM by emId;
if (EM exists?) then (yes)
else (no)
  :throw IllegalArgumentException\n"EM not found";
  stop
endif

:Query findOverlappingSMs(emId, start, end);
if (Overlapping SMs found?) then (yes)
  :throw IllegalStateException\n"SM overlaps with existing SM(s)";
  stop
else (no)
endif

:Check EM bounds;
if (EM.startTime == null OR\nSM.start < EM.start?) then (yes)
  :Expand EM.startTime = SM.startTime;
endif

if (EM.endTime == null OR\nSM.end > EM.end?) then (yes)
  :Expand EM.endTime = SM.endTime;
endif

if (EM bounds changed?) then (yes)
  :Save updated EM;
endif

:Save new SM;
:Return SM;

stop

@enduml
```

### PlantUML Diagram 8: CM Validation Activity

```plantuml
@startuml cm_validation
!theme plain

title CM Creation Validation Flow

start

:Receive createCM(smId, name, startTime, endTime);

:Find SM by smId;
if (SM exists?) then (yes)
else (no)
  :throw IllegalArgumentException\n"SM not found";
  stop
endif

if (CM.startTime < SM.startTime?) then (yes)
  :throw IllegalStateException\n"CM start must not be before SM start";
  stop
else (no)
endif

note right
  CM.endTime MAY exceed SM.endTime
  (~30% of CMs extend beyond parent)
end note

:Query findOverlappingCMs(smId, start, end);
if (Overlapping CMs found?) then (yes)
  :throw IllegalStateException\n"CM overlaps with existing CM(s)";
  stop
else (no)
endif

:Save new CM;
:Return CM;

stop

@enduml
```

### Delete Cascading

| Operation | Cascade Behavior | Post-Action |
|-----------|-----------------|-------------|
| `deleteEM(id)` | Delete all SMs → for each SM delete all CMs → delete EM | None |
| `deleteSM(id)` | Delete all CMs → delete SM | Recalculate EM bounds from remaining SMs |
| `deleteCM(id)` | Delete CM directly | None |

---

## 6. AI Integration Architecture

### 6.1 Tool Calling System

The application uses Spring AI's declarative tool mechanism. Tools are defined as `@Tool`-annotated
methods on `TimelineTools` and `TimelineConfigTools`, auto-discovered by `MethodToolCallbackProvider`.

#### Complete Tool Inventory

**Data Tools (TimelineTools.java -- 30 tools)**

| # | Tool Name | Category | Parameters | Returns |
|---|-----------|----------|-----------|---------|
| 1 | `getCurrentDateTime` | System | -- | String |
| 2 | `getAllEMs` | Query | -- | List\<EMDTO\> |
| 3 | `getEMById` | Query | id: Long | EMDTO |
| 4 | `getEMByName` | Query | name: String | EMDTO |
| 5 | `countEMs` | Query | -- | long |
| 6 | `getSMById` | Query | id: Long | SMDTO |
| 7 | `getSMByName` | Query | name: String | SMDTO |
| 8 | `getSMsForEM` | Query | emId: Long | List\<SMDTO\> |
| 9 | `getSMsForEMByName` | Query | emName: String | List\<SMDTO\> |
| 10 | `getAllSMs` | Query | -- | List\<SMDTO\> |
| 11 | `getActiveSMsAt` | Query | emId: Long, timestamp: String | List\<SMDTO\> |
| 12 | `countSMs` | Query | -- | long |
| 13 | `getCMById` | Query | id: Long | CMDTO |
| 14 | `getCMByName` | Query | name: String | CMDTO |
| 15 | `getCMsForSM` | Query | smId: Long | List\<CMDTO\> |
| 16 | `getCMsForSMByName` | Query | smName: String | List\<CMDTO\> |
| 17 | `getAllCMs` | Query | -- | List\<CMDTO\> |
| 18 | `getActiveCMsAt` | Query | smId: Long, timestamp: String | List\<CMDTO\> |
| 19 | `countCMs` | Query | -- | long |
| 20 | `createEM` | Create | name, startTime?, endTime? | EMDTO |
| 21 | `createSM` | Create | emId, name, startTime, endTime | SMDTO |
| 22 | `createCM` | Create | smId, name, startTime, endTime | CMDTO |
| 23 | `updateEM` | Update | id, name?, startTime?, endTime? | EMDTO |
| 24 | `updateSM` | Update | id, name?, startTime?, endTime? | SMDTO |
| 25 | `updateCM` | Update | id, name?, startTime?, endTime? | CMDTO |
| 26 | `deleteEM` | Delete | id: Long | String |
| 27 | `deleteSM` | Delete | id: Long | String |
| 28 | `deleteCM` | Delete | id: Long | String |
| 29 | `getTimelineStats` | Utility | -- | TimelineStats |
| 30 | `getServerInfo` | Utility | -- | ServerInfo |

**Visualization Tools (TimelineConfigTools.java -- 7 tools)**

| # | Tool Name | Parameters | Returns |
|---|-----------|-----------|---------|
| 31 | `configureTimelineDisplay` | smColor, cmColor, showLabels, tickMode | TimelineConfigDTO |
| 32 | `filterTimelineByEntities` | emIds, emNames | TimelineConfigDTO |
| 33 | `filterTimelineByTimeRange` | startTime, endTime | TimelineConfigDTO |
| 34 | `highlightTimelineElements` | emIds, smIds, cmIds, highlightColor | TimelineConfigDTO |
| 35 | `zoomTimeline` | zoomLevel, centerTime, rangeStart, rangeEnd | TimelineConfigDTO |
| 36 | `resetTimelineConfig` | -- | TimelineConfigDTO |
| 37 | `createCustomTimelineConfig` | smColor, cmColor, showLabels, zoomLevel, filterEmIds, highlightEmIds | TimelineConfigDTO |

### 6.2 Session Management

Chat sessions are stored in a `ConcurrentHashMap<String, ChatSession>`:

- **Max messages**: 20 per session (FIFO trimming)
- **TTL**: 30 minutes of inactivity
- **Cleanup**: `@Scheduled(fixedRate = 300000)` (every 5 minutes)
- **Session creation**: UUID generated on first request if no sessionId provided

### 6.3 Chat Flow

### PlantUML Diagram 9: AI Chat Flow (Complete)

```plantuml
@startuml ai_chat_flow
!theme plain

title AI Chat Flow with Tool Calling

actor User
participant "React\nChatPanel" as FE
participant "AIController" as AC
participant "TimelineAIService" as AIS
participant "ChatModel\n(Spring AI)" as CM
participant "OpenRouter\n/ LMStudio" as LLM
participant "ToolCallbackProvider" as TCP
participant "TimelineTools" as TT
participant "TimelineService" as TS

User -> FE : Type message + Send
FE -> AC : POST /api/ai/chat\n{ message, sessionId }
AC -> AIS : chat(message, sessionId)

AIS -> AIS : Get/create ChatSession\n(ConcurrentHashMap)
AIS -> AIS : session.updateLastAccess()

AIS -> AIS : Build message list:\n1. SystemMessage (from file)\n2. History messages\n3. UserMessage (current)

AIS -> AIS : Configure OpenAiChatOptions:\n- model (from ModelService)\n- temperature (0.3)\n- maxTokens (5000)\n- toolCallbacks (from provider)

AIS -> CM : call(Prompt)
CM -> LLM : HTTP POST /v1/chat/completions\n(messages + tool definitions)

LLM --> CM : Response with tool_calls[]

loop for each tool call
  CM -> TCP : resolve tool callback
  TCP -> TT : invoke @Tool method
  TT -> TS : business logic call
  TS --> TT : result
  TT --> TCP : EMDTO / SMDTO / CMDTO
  TCP --> CM : tool result
  CM -> LLM : Send tool results\nfor final response
end

LLM --> CM : Final text response
CM --> AIS : ChatResponse

AIS -> AIS : config = ConfigCapture.latest()\n(set by config tools via ToolContext)
AIS -> AIS : parseConfigFromResponse()\n(strip any CONFIG_START block; fallback parse)
AIS -> AIS : Store exchange in session\n(UserMessage + AssistantMessage)
AIS -> AIS : trimHistory(20)

AIS --> AC : ChatResult(text, sessionId, config?)
AC --> FE : { response, sessionId, config }
FE -> FE : Apply config to timeline\n(if config present)
FE -> FE : Reload EMs\n(data may have changed)
FE --> User : Display response

@enduml
```

### 6.4 Timeline Config via AI

The AI controls the timeline view through the config tools (`TimelineConfigTools`). The config reaches
the UI as the tool built it; the model does not retype it:

1. `TimelineAIService.chat()` creates one `ConfigCapture` per request and passes it in the tool context
   (`OpenAiChatOptions.toolContext(...)`). Spring AI does not send the tool context to the model.
2. Each config tool takes a `ToolContext` parameter and records its `TimelineConfigDTO` in the capture.
   The last config wins. MCP calls carry a tool context without the capture key, so the tools skip the capture.
3. After the call, the service uses `ConfigCapture.latest()` as the config.
4. `parseConfigFromResponse()` removes any `CONFIG_START`/`CONFIG_END` block from the reply text, also when
   its JSON does not parse. Its parse result is used only when no config tool ran.
5. If the reply is empty after this, the text is "The timeline view is updated."
6. The session history stores the clean text, not the raw reply.

Before this, the system prompt told the model to copy the tool JSON between the markers. Free models often
copied it in the wrong shape (for example display keys at the top level). The parse then failed, the raw block
showed in the chat, and the view did not change.

The frontend applies the config to `ConfigurableTimeline`, enabling AI-driven zoom, filter,
highlight, and style changes.

### 6.5 Provider Architecture

### PlantUML Diagram 10: AI Provider Component

```plantuml
@startuml ai_providers
!theme plain
skinparam componentStyle rectangle

title AI Provider Architecture

package "Spring AI" {
  [ChatModel] as cm
  [OpenAiChatOptions] as opts
}

package "Configuration" {
  [ChatClientConfiguration] as ccc
  [OpenRouterHeadersProperties] as orhp
  [AIProperties] as aip
}

package "Profiles" {
  [application-openrouter.yml\n- api-key: ${OPENAI_API_KEY}\n- base-url: openrouter.ai/api\n- headers: enabled\n- temperature: 0.3] as prof_or
  [application-lmstudio.yml\n- api-key: "dummy"\n- base-url: localhost:1234\n- headers: disabled\n- timeout: 60s] as prof_lm
}

package "System Prompts" {
  [system-prompt-openrouter.txt] as sp_or
  [system-prompt-lmstudio.txt] as sp_lm
}

prof_or --> ccc : profile=openrouter (default)
prof_lm --> ccc : profile=lmstudio

ccc --> cm : RestClientCustomizer\n(adds HTTP-Referer, X-Title\nfor OpenRouter only)

aip --> ccc : timeout, prompt path
orhp --> ccc : referer, title, enabled flag

sp_or --> cm : loaded at @PostConstruct
sp_lm --> cm : loaded at @PostConstruct

@enduml
```

### PlantUML Diagram 11: Chat Session Lifecycle

```plantuml
@startuml session_lifecycle
!theme plain

title Chat Session State Machine

[*] --> Created : First message\n(sessionId == null)

Created --> Active : Session stored in\nConcurrentHashMap

Active --> Active : New message\n(updateLastAccess)

Active --> Trimming : messages.size() > 20

Trimming --> Active : Remove oldest\nmessages (FIFO)

Active --> Expired : 30 min inactivity\n(no messages)

Expired --> Removed : @Scheduled cleanup\n(every 5 min)

Active --> Removed : clearSession()\nDELETE /chat/session/{id}

Removed --> [*]

@enduml
```

---

## 7. MCP Server Architecture

The backend also runs as an MCP (Model Context Protocol) server using Spring AI's
`spring-ai-starter-mcp-server-webmvc`. This allows external MCP clients (Claude Desktop,
custom tools) to connect and use timeline tools.

### MCP Capabilities

| Type | Count | Source |
|------|-------|--------|
| Tools | 37 | TimelineTools (31) + TimelineConfigTools (7) -- via `MethodToolCallbackProvider` |
| Resources | 12 | `TimelineMcpResources.java` -- `SyncResourceSpecification` beans |
| Prompts | 8 | `TimelineMcpPrompts.java` -- `SyncPromptSpecification` beans |

### Resource URI Scheme

| URI | Description |
|-----|-------------|
| `timeline://ems` | All EMs |
| `timeline://sms` | All SMs |
| `timeline://cms` | All CMs |
| `timeline://stats` | Entity counts |
| `timeline://em/id/{id}` | EM by ID |
| `timeline://em/name/{name}` | EM by name |
| `timeline://sm/id/{id}` | SM by ID |
| `timeline://sm/name/{name}` | SM by name |
| `timeline://cm/id/{id}` | CM by ID |
| `timeline://cm/name/{name}` | CM by name |
| `timeline://em/{emId}/sms` | SMs for EM |
| `timeline://sm/{smId}/cms` | CMs for SM |

### Prompt Templates

| Name | Parameters | Purpose |
|------|-----------|---------|
| `system-prompt` | -- | Base system prompt |
| `analyze-em` | emName | Analyze specific EM |
| `find-time-gaps` | -- | Find gaps in timeline |
| `create-timeline` | description | Create timeline from description |
| `compare-ems` | emName1, emName2 | Compare two EMs |
| `timeline-summary` | -- | Summarize full timeline |
| `active-at-time` | timestamp | What was active at time |
| `configure-visualization` | instruction | Modify timeline display |

### PlantUML Diagram 12: MCP Protocol Flow

```plantuml
@startuml mcp_protocol
!theme plain

title MCP Protocol Message Exchange

participant "MCP Client\n(Claude Desktop)" as client
participant "Spring MCP Server\n(/sse, /mcp/message)" as server
participant "ToolCallbackProvider" as tools
participant "Resources" as res

client -> server : GET /sse
server --> client : SSE stream opened\n(session ID + message endpoint)

client -> server : POST /mcp/message\n{ "method": "initialize" }
server --> client : { capabilities: { tools, resources, prompts } }

client -> server : POST /mcp/message\n{ "method": "tools/list" }
server --> client : { tools: [ 37 tool definitions ] }

client -> server : POST /mcp/message\n{ "method": "resources/list" }
server --> client : { resources: [ 12 resource URIs ] }

client -> server : POST /mcp/message\n{ "method": "tools/call",\n  "params": { "name": "getAllEMs" } }
server -> tools : resolve + invoke getAllEMs()
tools --> server : List<EMDTO>
server --> client : { result: [...] }

client -> server : POST /mcp/message\n{ "method": "resources/read",\n  "params": { "uri": "timeline://stats" } }
server -> res : read stats resource
res --> server : { emCount, smCount, cmCount }
server --> client : { contents: [...] }

@enduml
```

### PlantUML Diagram 13: MCP Server Component

```plantuml
@startuml mcp_components
!theme plain
skinparam componentStyle rectangle

title MCP Server Architecture

package "McpServerConfiguration" {
  [ToolCallbackProvider\n(Primary Bean)] as tcp
  [WebMvcSseServerTransportProvider] as stp
  [RouterFunction\n(GET /sse, POST /mcp/message)] as rf
}

package "Tool Sources" {
  [TimelineTools\n(@Tool x 31)] as tt
  [TimelineConfigTools\n(@Tool x 7)] as tct
}

package "Resource Specifications" {
  [TimelineMcpResources\n(12 SyncResourceSpecification beans)] as tmr
}

package "Prompt Specifications" {
  [TimelineMcpPrompts\n(8 SyncPromptSpecification beans)] as tmp
}

tt --> tcp : MethodToolCallbackProvider
tct --> tcp : MethodToolCallbackProvider
tmr --> stp : registered at startup
tmp --> stp : registered at startup
tcp --> stp : tools available
stp --> rf : handles SSE + JSON-RPC

@enduml
```

---

## 8. Live Timeline Generation

The live feed generates EMs, SMs, and CMs in real-time with configurable time compression,
broadcasting events via Server-Sent Events (SSE).

### Generation Parameters

| Parameter | Value |
|-----------|-------|
| EM spawn interval | Every 8 simulated seconds |
| SMs per EM | 2-4 (random) |
| SM duration | 5-15 seconds |
| CM probability | 70% |
| CM extension chance | 30% (extends beyond SM end) |
| Default speed | 10x time compression |
| Max concurrent EMs | Unlimited (each in own GenerationContext) |
| Thread pool | ScheduledExecutorService (10 threads) |

### PlantUML Diagram 14: Live Generation Sequence

```plantuml
@startuml live_generation
!theme plain

title Live Timeline Generation Flow

participant "User" as user
participant "LiveTimelineController" as ctrl
participant "LiveTimelineGenerator" as gen
participant "TimelineService" as ts
participant "SseEmitter[]" as sse
participant "Frontend\n(useLiveFeed)" as fe

user -> ctrl : POST /start
ctrl -> gen : start()
gen -> gen : running = true\nschedule spawnNewEM()

gen -> ts : createEM("E" + count)
ts --> gen : EM created
gen -> sse : broadcastEvent(EM_CREATED, em)
sse --> fe : SSE: { type: "EM_CREATED", data: em }

gen -> gen : schedule startNewSM()
gen -> ts : createSM(emId, name, start, end)
ts --> gen : SM created
gen -> sse : broadcastEvent(SM_CREATED, sm)
sse --> fe : SSE: { type: "SM_CREATED", data: sm }

alt 70% probability
  gen -> gen : schedule startNewCM()
  gen -> ts : createCM(smId, name, start, end)
  ts --> gen : CM created
  gen -> sse : broadcastEvent(CM_CREATED, cm)
  sse --> fe : SSE: { type: "CM_CREATED", data: cm }
end

gen -> gen : schedule endCurrentSM()
gen -> sse : broadcastEvent(SM_UPDATED, sm)

alt more SMs needed
  gen -> gen : schedule startNewSM()
else EM complete
  gen -> ts : updateEM(id, endTime)
  gen -> sse : broadcastEvent(EM_UPDATED, em)
  gen -> gen : remove from activeContexts
end

@enduml
```

### PlantUML Diagram 15: GenerationContext State

```plantuml
@startuml generation_context
!theme plain

title GenerationContext Lifecycle

[*] --> Spawned : spawnNewEM()

Spawned --> CreatingSM : startNewSM()\nschedule after delay

CreatingSM --> CreatingCM : 70% probability\nstartNewCM()

CreatingSM --> EndingSM : no CM needed\nschedule endCurrentSM()

CreatingCM --> EndingSM : CM created\nschedule endCurrentSM()

EndingSM --> CreatingSM : smCount < targetSMs\nschedule next SM

EndingSM --> Complete : smCount == targetSMs\nupdateEM endTime

Complete --> [*] : remove from\nactiveContexts

@enduml
```

### PlantUML Diagram 16: Live Generation System Component

```plantuml
@startuml live_system
!theme plain
skinparam componentStyle rectangle

title Live Generation System

package "Backend" {
  [LiveTimelineController\n/api/timeline/live] as ctrl
  [LiveTimelineGenerator] as gen
  [ScheduledExecutorService\n(10 threads)] as exec
  [CopyOnWriteArrayList\n<SseEmitter>] as emitters
  [TimelineService] as ts
  database "H2" as db
}

package "Frontend" {
  [useLiveFeed hook\n(EventSource)] as hook
  [LiveControlPanel] as lcp
  [App.tsx\nhandleLiveEvent()] as app
}

ctrl --> gen : start/stop/reset/speed
gen --> exec : schedule tasks
gen --> ts : createEM/SM/CM
ts --> db : JDBC
gen --> emitters : broadcastEvent()
emitters --> hook : SSE events
hook --> app : onEvent callback
lcp --> ctrl : HTTP calls
app --> app : setState (ems, liveStatus)

@enduml
```

---

## 9. Speech-to-Text Integration

The speech system uses Spring AI's `OpenAiAudioTranscriptionModel` pointed at a local Whisper server
that implements the OpenAI-compatible `/v1/audio/transcriptions` endpoint.

### PlantUML Diagram 17: Speech-to-Text Flow

```plantuml
@startuml speech_flow
!theme plain

title Speech-to-Text Flow

actor User
participant "MicrophoneButton" as mic
participant "useSpeechRecording\n(MediaRecorder API)" as rec
participant "speechApi" as api
participant "SpeechController" as ctrl
participant "SpeechService" as svc
participant "OpenAiAudio\nTranscriptionModel" as model
participant "Whisper Server\n(localhost:8000)" as whisper

User -> mic : Click (start recording)
mic -> rec : toggleRecording()
rec -> rec : getUserMedia()\nMediaRecorder.start()
rec -> rec : Collect audio chunks

User -> mic : Click (stop recording)
rec -> rec : MediaRecorder.stop()
rec -> rec : Create Blob from chunks\n(audio/webm;codecs=opus)

rec -> api : transcribe(blob, language)
api -> ctrl : POST /api/speech/transcribe\n(multipart: file + language)
ctrl -> svc : transcribe(audioFile, language)
svc -> model : call(AudioTranscriptionPrompt)
model -> whisper : POST /v1/audio/transcriptions\n(multipart: file, model, language)
whisper --> model : { "text": "..." }
model --> svc : TranscriptionResponse
svc --> ctrl : TranscriptionResponse
ctrl --> api : { text, success: true }
api --> rec : text

alt autoSendAfterTranscription
  rec -> rec : onTranscriptionComplete(text)
  rec --> User : Message sent to chat
else manual review
  rec --> User : Text placed in input field
end

@enduml
```

---

## 10. Frontend Architecture

### Component Tree

The main screen uses a railway-timetable metaphor (see the root `DESIGN.md`).

```
App
├── app-bar (top bar, 56px, 2px yellow rule)
│   ├── Wordmark "Timeline Viewer"
│   ├── LiveControlPanel (status pill, Start/Stop, Reset, speed slider 1-50x)
│   ├── "Live connection lost" warning (when SSE drops)
│   ├── View chip "View set by assistant: …" + Reset view (when an AI config is active)
│   ├── Model ID (hidden below 1280px)
│   ├── Clock (local time HH:MM:SS)
│   └── Assistant button (when the chat is hidden)
│
├── app-work (CSS Grid: timeline + 320px ledger)
│   ├── ConfigurableTimeline (SVG)
│   │   ├── Window switch (1m/5m/15m/1h/All), span, EM/SM/CM totals, legend
│   │   ├── Sticky time axis with red now flag
│   │   ├── EM rows (~51px; name + phase), running EMs first while following now; one roving Tab stop
│   │   ├── SM bars: completed solid, running yellow to now + outline, scheduled dashed
│   │   ├── CM lines on 2 alternating lanes; dashed past the SM end
│   │   └── Filter/zoom/highlight from TimelineConfig; tooltip and marker
│   │
│   └── TimetableLedger (selected EM)
│       ├── Header: name, status, EM switcher, departed, elapsed, stops
│       ├── Table: Stop / Arr / Dep / Dur (SMs, CMs indented; running: Dep —, Dur elapsed/planned)
│       └── Detail for the selected SM/CM
│
└── app-chat (360px, collapsible; "/" opens and focuses)
    └── ChatPanel
        ├── Header: Assistant, Clear, hide button, ModelSelector
        ├── Welcome screen (example queries)
        ├── Message history; EM/SM/CM names in replies select the item
        ├── Typing indicator
        ├── Input textarea (Ctrl+Enter to send)
        ├── MicrophoneButton
        └── SpeechSettings (language, auto-send)
```

### PlantUML Diagram 18: Frontend Component Diagram

```plantuml
@startuml frontend_components
!theme plain
skinparam componentStyle rectangle

title Frontend Component Architecture

package "App.tsx (State Owner)" {
  [App\n- ems: EM[]\n- chatMessages[]\n- timelineConfig\n- chatSessionId\n- liveStatus] as app
}

package "Timeline Section" {
  [ConfigurableTimeline\n(SVG rendering)] as ct
  [LiveControlPanel\n(Start/Stop/Reset/Speed)] as lcp
}

package "Chat Section" {
  [ChatPanel\n(Messages + Input)] as cp
  [ModelSelector\n(Dropdown + Filters)] as ms
  [MicrophoneButton] as mb
  [SpeechSettings\n(Language + AutoSend)] as ss
}

package "Hooks" {
  [useLiveFeed\n(EventSource SSE)] as ulf
  [useSpeechRecording\n(MediaRecorder)] as usr
}

package "API Modules" {
  [timelineApi] as ta
  [liveApi] as la
  [modelApi] as ma
  [speechApi] as sa
}

component "Clock" as clk

app --> ct : ems, config
app --> lcp : liveStatus, callbacks
app --> cp : messages, onSend
app --> clk

cp --> ms : onModelChange
cp --> mb : recordingState, onClick
cp --> ss : settings

ulf --> app : onEvent
usr --> cp : recordingState, transcription

ta --> app : getAllEMs, chat
la --> app : start, stop, reset
ma --> ms : getStatus, selectModel
sa --> usr : transcribe

@enduml
```

### PlantUML Diagram 19: Frontend Data Flow Sequence

```plantuml
@startuml frontend_dataflow
!theme plain

title Frontend Data Flow

participant "App.tsx" as app
participant "timelineApi" as tapi
participant "liveApi" as lapi
participant "useLiveFeed" as ulf
participant "Backend" as be

== Page Load ==

app -> tapi : getAllEMs()
tapi -> be : GET /api/timeline/ems
be --> tapi : EM[] (with nested SMs, CMs)
tapi --> app : setEMs(data)

app -> lapi : getStatus()
lapi -> be : GET /api/timeline/live/status
be --> lapi : LiveStatus
lapi --> app : setLiveStatus(data)

app -> ulf : connect EventSource
ulf -> be : GET /api/timeline/live/stream
be --> ulf : SSE connection established

== Live Event ==

be --> ulf : event: { type: "SM_CREATED", data: sm }
ulf -> app : handleLiveEvent(event)
app -> app : setEMs(prev =>\nupdate EM with new SM)

== Chat Message ==

app -> tapi : chat(message, sessionId)
tapi -> be : POST /api/ai/chat
be --> tapi : { response, sessionId, config? }
tapi --> app : setChatMessages([...msgs, response])
app -> app : setChatSessionId(id)

opt config returned
  app -> app : setTimelineConfig(config)
end

app -> tapi : getAllEMs()
note right: Reload in case\nAI modified data

@enduml
```

### Styling System

The frontend uses CSS custom properties in `frontend/src/index.css`. The full system is in the root `DESIGN.md`. Main tokens:

| Variable | Value | Usage |
|----------|-------|-------|
| `--bg` | `#0f1626` | Night navy ground |
| `--ink` | `#efe6d2` | Cream text |
| `--done` | `#253252` | Completed SM fill |
| `--done-cm` | `#3a4a6e` | Completed CM fill |
| `--signal` | `#f2c230` | Running service and the primary live control only |
| `--stop` | `#e5533d` | Now-line and errors only |

---

## 11. Configuration Architecture

### Spring Profiles

| Profile | Provider | Key Settings |
|---------|----------|-------------|
| `openrouter` (default) | OpenRouter cloud API | API key required, HTTP-Referer/X-Title headers enabled, timeout 30s |
| `lmstudio` | Local LMStudio server | Dummy API key, no headers, localhost:1234, timeout 60s |

### PlantUML Diagram 20: Configuration Architecture

```plantuml
@startuml config_architecture
!theme plain
skinparam componentStyle rectangle

title Configuration Architecture

package "YAML Files" {
  [application.yml\n- H2 database\n- Whisper audio config\n- Speech properties\n- Logging] as yml_base
  [application-openrouter.yml\n- API key + base URL\n- model + temperature\n- headers enabled\n- timeout 30s] as yml_or
  [application-lmstudio.yml\n- dummy key\n- localhost:1234\n- headers disabled\n- timeout 60s] as yml_lm
}

package "Environment Variables" {
  [OPENAI_API_KEY\nOPENAI_BASE_URL\nOPENAI_MODEL\nSPRING_PROFILES_ACTIVE\nWHISPER_URL\nWHISPER_MODEL\nWHISPER_ENABLED\nAPP_DATA_INIT_SAMPLE_DATA] as env
}

package "Configuration Beans" {
  [ChatClientConfiguration\n- RestClientCustomizer (headers)\n- RestClientCustomizer (timeout)] as ccc
  [OpenRouterHeadersProperties\n(enabled, referer, title)] as orhp
  [AIProperties\n(systemPromptPath, requestTimeout)] as aip
  [SpeechProperties\n(enabled, whisperUrl, model)] as sp
  [TranscriptionConfiguration\n(OpenAiAudioTranscriptionModel)] as tc
  [JacksonConfig\n(JavaTimeModule, UTC)] as jc
  [DataInitializer\n(sample data, 8 EMs)] as di
}

env --> yml_base : overrides
yml_base --> ccc
yml_or --> orhp
yml_lm --> orhp
orhp --> ccc : conditional header injection
aip --> ccc
sp --> tc
di .> yml_base : app.data.init-sample-data

@enduml
```

### Environment Variable Reference

| Variable | Default | Description |
|----------|---------|-------------|
| `OPENAI_API_KEY` | *(required for AI)* | API key for OpenRouter or LLM provider |
| `OPENAI_BASE_URL` | `https://openrouter.ai/api` | LLM API base URL |
| `OPENAI_MODEL` | `openrouter/free` | Default model |
| `SPRING_PROFILES_ACTIVE` | `openrouter` | Active Spring profile |
| `WHISPER_URL` | `http://localhost:8000` | Whisper server address |
| `WHISPER_MODEL` | `Systran/faster-whisper-small` | Speech model |
| `WHISPER_ENABLED` | `true` | Enable/disable speech |
| `APP_DATA_INIT_SAMPLE_DATA` | `false` | Load 8 sample EMs on startup |

---

## 12. Data Transfer Objects

### PlantUML Diagram 21: DTO Structure

```plantuml
@startuml dto_classes
!theme plain
skinparam classAttributeIconSize 0

title Data Transfer Objects

package "Timeline DTOs (TimelineDTO.java)" {
  class EMResponse <<record>> {
    id : Long
    name : String
    sms : List<SMResponse>
  }
  class SMResponse <<record>> {
    id : Long
    emId : Long
    name : String
    startTime : Instant
    endTime : Instant
    cms : List<CMResponse>
  }
  class CMResponse <<record>> {
    id : Long
    smId : Long
    name : String
    startTime : Instant
    endTime : Instant
  }
  class CreateEMRequest <<record>> {
    name : String
  }
  class CreateSMRequest <<record>> {
    emId : Long
    name : String
    startTime : Instant
    endTime : Instant
  }
  class CreateCMRequest <<record>> {
    smId : Long
    name : String
    startTime : Instant
    endTime : Instant
  }
  class ChatRequest <<record>> {
    message : String
    sessionId : String
  }
  class ChatResponse <<record>> {
    response : String
    sessionId : String
    config : TimelineConfigDTO
  }
}

package "AI Tool DTOs (AIResponseDTO.java)" {
  class EMDTO <<record>> {
    id : Long
    name : String
    startTime : String (UTC ISO)
    endTime : String (UTC ISO)
  }
  class SMDTO <<record>> {
    id : Long
    emId : Long
    name : String
    startTime : String (UTC ISO)
    endTime : String (UTC ISO)
  }
  class CMDTO <<record>> {
    id : Long
    smId : Long
    name : String
    startTime : String (UTC ISO)
    endTime : String (UTC ISO)
  }
}

note bottom of EMDTO
  AI tools return String timestamps
  (pre-formatted in UTC) to avoid
  serialization issues with Instant
end note

EMResponse *-- SMResponse
SMResponse *-- CMResponse

@enduml
```

### Why Two Sets of DTOs?

| DTO Set | Used By | Timestamps |
|---------|---------|-----------|
| `EMResponse`/`SMResponse`/`CMResponse` | REST controllers | `Instant` (Jackson serializes to ISO-8601) |
| `EMDTO`/`SMDTO`/`CMDTO` | AI tools | Pre-formatted `String` (UTC ISO-8601) |

The AI tool DTOs use pre-formatted strings to prevent serialization issues when Spring AI
passes results back to the LLM -- some models handle JSON timestamps inconsistently.

---

## 13. Error Handling

### Exception Strategy

| Layer | Exception | Condition |
|-------|-----------|-----------|
| Domain (`@PrePersist`) | `IllegalStateException` | startTime >= endTime |
| Service | `IllegalArgumentException` | Entity not found |
| Service | `IllegalStateException` | Business rule violation (overlap, constraint) |
| AI Service | Catch-all → user message | Any exception during chat returns friendly error |
| AI Service | Timeout detection | Walks exception cause chain for `SocketTimeoutException` |

### AI Error Recovery

`TimelineAIService.chat()` wraps the entire flow in try/catch:

```
try {
  // ... build prompt, call model, parse response
} catch (Exception e) {
  // Walk cause chain for SocketTimeoutException
  if (timeout) return "Request timed out..."
  // Otherwise return generic error
  return "I encountered an error: " + e.getMessage()
}
```

This ensures the chat interface never shows raw stack traces to the user.

---

## 14. Known Issues and Technical Debt

### From Code Review (improvements.md)

| Issue | Severity | Description |
|-------|----------|-------------|
| EMResponse missing time bounds | Medium | `EMResponse` DTO lacks `startTime`/`endTime` fields -- frontend can't display EM time range |
| UTC vs local time | Low | `ConfigurableTimeline` renders labels in browser local time while backend is UTC |
| Speed slider range mismatch | Low | Frontend caps at 50x but backend accepts 1-100x |
| Naming inconsistency | Resolved | DataInitializer and LiveGenerator both name EMs "EM" + number (EM1, EM2) |
| N+1 query pattern | Low | `TimelineController.getAllEMs()` fetches SMs/CMs per EM (N+1) |

### Deprecated Code

None. Commit `5330437` (2026-02-18) deleted the legacy MCP code (`ToolCallbackConfig`, `McpController`,
`McpDispatcher`, `McpToolRegistry`, `McpPromptProvider`, `McpModels`, `McpSchemas`).
`McpServerConfiguration` and the Spring AI MCP Server Boot Starter replace it.

---

*Generated: 2026-02-07 | 21 PlantUML diagrams | Timeline Viewer v1.0*
