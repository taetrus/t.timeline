# CLAUDE.md - AI Assistant Guide for Timeline Viewer

## Project Overview

**Timeline Viewer** is an AI-powered hierarchical state machine tracking system with timeline visualization and natural language query capabilities. The application combines Spring Boot backend with Spring AI function calling, React/TypeScript frontend, and OpenRouter API integration for LLM-based interactions.

## Additional Instructions

For every project, write a detailed FOR[kerem].md file that explains the whole project in plain language.

Explain the technical architecture, the structure of the codebase and how the various parts are connected, the technologies used, why we made these technical decisions, and lessons I can learn from it (this should include the bugs we ran into and how we fixed them, potential pitfalls and how to avoid them in the future, new technologies used, how good engineers think and work, best practices, etc).

It should be very engaging to read; don't make it sound like boring technical documentation/textbook. Where appropriate, use analogies and anecdotes to make it more understandable and memorable.

### Key Information

- **Repository**: t.timeline
- **Primary Language**: Java 21 (Backend), TypeScript (Frontend)
- **Framework**: Spring Boot 3.5.9, Spring AI 1.1.2, React 18
- **Database**: H2 (in-memory)
- **AI Integration**: Spring AI with OpenRouter API
- **Build Tools**: Maven (backend), Vite (frontend)

### Purpose

Track hierarchical time-bound intervals through:
- **EM**: Top-level tracked objects (e.g., production runs, build pipelines, patient visits)
- **SM**: Non-overlapping time intervals belonging to EMs (e.g., processing stages)
- **CM**: Nested intervals within SMs that may extend beyond parent boundaries

### CRITICAL: Name-Based Lookups

When users refer to "EM1", "SM3", "CM7" etc., they are referring to the **NAME field**, NOT the database ID. The codebase includes name-based lookup tools that should be used for these queries. Only use ID-based lookups when the user explicitly says "id".

## Codebase Structure

```
t.timeline/
├── src/main/java/com/kk/timeline/
│   ├── TimelineApplication.java          # Spring Boot main entry point (@EnableScheduling)
│   ├── domain/                            # JPA domain classes
│   │   ├── EM.java                       # EM model (top-level objects)
│   │   ├── SM.java                       # SM model (time intervals)
│   │   ├── CM.java                       # CM model (nested intervals)
│   │   └── S.java                        # Sensor data (unused in UI)
│   ├── repository/                        # Spring Data JPA repositories
│   │   ├── EMRepository.java             # EM queries + findByName
│   │   ├── SMRepository.java             # SM queries + findByName + overlap detection
│   │   ├── CMRepository.java             # CM queries + findByName + overlap detection
│   │   └── SRepository.java
│   ├── service/                           # Business logic
│   │   ├── TimelineService.java          # CRUD + validation (CRITICAL)
│   │   ├── SpeechService.java            # Spring AI audio transcription (Whisper API)
│   │   ├── AudioConverter.java           # WebM/Opus -> WAV conversion with ffmpeg
│   │   └── ModelService.java             # AI model list + selection
│   ├── ai/                                # AI integration (Spring AI)
│   │   ├── TimelineAIService.java        # Main AI service with session history
│   │   ├── TimelineTools.java            # Data @Tool methods (30 tools)
│   │   ├── TimelineConfigTools.java      # Display-config @Tool methods (7 tools)
│   │   ├── ConfigCapture.java            # Per-request holder: config tools -> UI (via ToolContext)
│   │   └── AIResponseDTO.java            # Tool response DTOs with UTC string timestamps
│   ├── mcp/                               # MCP server (Spring AI MCP Server Boot Starter)
│   │   ├── McpServerConfiguration.java   # ToolCallbackProvider bean (shared by chat + MCP)
│   │   ├── TimelineMcpResources.java     # MCP resources + resource templates
│   │   └── TimelineMcpPrompts.java       # MCP prompts
│   ├── live/                              # Live feed simulation
│   │   ├── LiveTimelineGenerator.java    # Generates EMs/SMs/CMs and streams SSE events
│   │   ├── LiveEvent.java                # SSE event payload
│   │   └── LiveStatus.java               # Generator status
│   ├── controller/                        # REST API
│   │   ├── TimelineController.java       # Timeline CRUD endpoints
│   │   ├── LiveTimelineController.java   # Live feed SSE + start/stop/reset/speed
│   │   ├── AIController.java             # AI chat endpoint
│   │   ├── SpeechController.java         # Speech-to-text endpoints
│   │   └── ModelController.java          # Model selection endpoints
│   ├── config/                            # Configuration
│   │   ├── DataInitializer.java          # Sample data (8 EMs) - OFF by default
│   │   ├── AIProperties.java             # app.ai.* (system prompt path, request timeout)
│   │   ├── ChatClientConfiguration.java  # RestClientCustomizers: OpenRouter headers + timeout
│   │   ├── TranscriptionConfiguration.java # Audio transcription config notes
│   │   ├── SpeechProperties.java         # Speech-to-text config (app.speech.*)
│   │   ├── JacksonConfig.java            # UTC serialization for Instant
│   │   ├── OpenRouterHeadersProperties.java  # Config properties
│   │   ├── OpenRouterHeaderInterceptor.java  # HTTP interceptor
│   │   └── RestClientConfig.java         # RestTemplate bean + customizer
│   └── dto/                               # Data Transfer Objects
│       ├── TimelineDTO.java              # Timeline data transfer object
│       ├── TimelineConfigDTO.java        # Display config returned by config tools
│       ├── SpeechDTO.java                # Transcription request/response
│       └── ModelDTO.java                 # Model status/selection
│
├── src/main/resources/
│   ├── application.yml                    # Common config: DB, speech, MCP server, logging
│   ├── application-openrouter.yml         # OpenRouter profile (default)
│   ├── application-lmstudio.yml           # LMStudio profile
│   └── prompts/                           # System prompts, one per profile
│
├── src/test/java/.../TimelineApplicationTests.java  # Context-load test
├── src/test/java/.../ai/TimelineAIServiceConfigTest.java  # Config hand-off tests
│
├── frontend/                              # React + TypeScript
│   ├── src/
│   │   ├── main.tsx                      # React entry point
│   │   ├── App.tsx                       # Main component
│   │   ├── types.ts                      # TypeScript types (EM, SM, CM, Speech, Model)
│   │   ├── api.ts                        # Axios API client (timeline, speech, model)
│   │   ├── timeFormat.ts                 # Clock/duration formatting + phase (scheduled/running/done)
│   │   ├── assets/fonts/                 # Self-hosted Barlow Semi Condensed + Martian Mono
│   │   ├── hooks/
│   │   │   ├── useLiveFeed.ts            # SSE subscription hook (connection state)
│   │   │   ├── useNow.ts                 # Current time, ticks each second
│   │   │   └── useSpeechRecording.ts     # MediaRecorder + transcription hook
│   │   └── components/
│   │       ├── ConfigurableTimeline.tsx  # Service graph (SVG) driven by AI display config
│   │       ├── TimetableLedger.tsx       # Timetable for the selected EM
│   │       ├── LiveControlPanel.tsx      # Live feed controls
│   │       ├── Clock.tsx                 # Clock display
│   │       ├── ChatPanel.tsx             # AI chat interface with voice input
│   │       ├── ModelSelector.tsx         # Model dropdown with filter checkboxes
│   │       ├── MicrophoneButton.tsx      # Toggle recording button
│   │       └── SpeechSettings.tsx        # Language selection + auto-send
│   ├── public/favicon.svg                # Favicon
│   ├── vite.config.ts                    # Vite config: proxy, allowedHosts (Tailscale, Codespaces)
│   └── package.json                      # npm dependencies
│
├── .devcontainer/                         # GitHub Codespaces dev container (devcontainer.json)
├── docs/                                  # Detailed docs (backend/, frontend/, MCP, live feed)
│   ├── ARCHITECTURE.md                   # Architecture and design document (PlantUML)
│   └── FOR[kerem].md                     # Plain-language project story
├── whisper_server.py                      # Standalone Python Whisper server
├── start-whisper.ps1                      # PowerShell script to start Docker Whisper
├── start-whisper.sh                       # Bash script to start Docker Whisper (macOS/Linux)
├── pom.xml                                # Maven config
├── README.md                              # Main documentation
├── QUICKSTART.md                          # Setup guide (includes speech setup)
├── PRODUCT.md                             # Product context for the Impeccable design skill
├── DESIGN.md                              # Visual design system (Impeccable)
├── PLANNING.md                            # Jira-style breakdown with SP estimates
├── AGENTS.md / HELP.md                    # Agent guide / help
└── TROUBLESHOOTING.md                     # Common issues
```

## Domain Model & Business Rules

### Critical Constraints

**IMPORTANT**: These rules are enforced in `TimelineService.java` - understand them before modifying code:

#### 1. SM (Non-overlapping Time Intervals)
- **Non-overlapping**: Multiple SMs per EM CANNOT overlap in time
- **Contiguous**: SMs should be contiguous (SM2 starts where SM1 ends)
- **Format**: `[startTime, endTime)` - inclusive start, exclusive end
- **Duration**: Typically 5-12 minutes with seconds precision
- **Validation**: `smRepository.findOverlappingSMs()` checks for conflicts

#### 2. CM (Nested Intervals)
- **Start constraint**: CM must start at or after parent SM start time
- **Extension allowed**: CMs MAY extend beyond parent SM end time (30% do in test data)
- **Non-overlapping**: At most one CM active at any instant per SM
- **Duration**: Typically 60-80% of parent SM duration
- **Validation**: `cmRepository.findOverlappingCMs()` checks for conflicts

#### 3. Time Scale (Updated 2024-12-28)
- **Precision**: Seconds (ISO-8601: `2024-01-01T10:00:00Z`)
- **Scale**: Minutes/seconds, NOT days
- **EM duration**: 15-45 minutes total per EM
- **Display format**: `HH:MM:SS` in frontend

### Data Model Classes

**EM.java** (Top-level tracked object):
```java
@Entity
@Table(name = "ems")
public class EM {
    private Long id;
    private String name;  // e.g., "EM1", "EM2" - used for user lookups
    private Instant startTime;
    private Instant endTime;
    // One-to-many relationship with SMs
}
```

**SM.java** (Time interval):
```java
@Entity
@Table(name = "sms")
public class SM {
    private Long id;
    private Long emId;          // Foreign key to EM
    private String name;        // e.g., "SM1" - used for user lookups
    private Instant startTime;
    private Instant endTime;
    // One-to-many relationship with CMs
}
```

**CM.java** (Nested interval):
```java
@Entity
@Table(name = "cms")
public class CM {
    private Long id;
    private Long smId;          // Foreign key to SM
    private String name;        // e.g., "CM1" - used for user lookups
    private Instant startTime;
    private Instant endTime;
    // May extend beyond SM.endTime
}
```

## AI Integration Architecture

### Current Implementation: Spring AI Tool Calling (1.1.2)

The application uses **declarative tools** (NOT context-based prompting) to let the LLM interact with timeline data. Tools are defined with `@Tool` on `TimelineTools` and `TimelineConfigTools` methods and exposed via one `MethodToolCallbackProvider`. The same provider serves the chat endpoint and the MCP server.

#### Available Tools - 37 Total (30 in TimelineTools.java, 7 in TimelineConfigTools.java)

**System Tools:**
1. **getCurrentDateTime** → `String` - Get current server date/time

**Query Tools - EMs (by ID):**
2. **getAllEMs** → `List<EM>` - Get all EMs
3. **getEMById** → `EM` - Get EM by ID
4. **countEMs** → `long` - Count total EMs

**Query Tools - EMs (by Name) - PREFERRED:**
5. **getEMByName** → `EM` - Find EM by name (e.g., "EM1", "EM5")

**Query Tools - SMs (by ID):**
6. **getSMById** → `SM` - Get SM by ID
7. **getSMsForEM** → `List<SM>` - Get SMs for EM by EM ID
8. **getAllSMs** → `List<SM>` - Get all SMs across all EMs
9. **getActiveSMsAt** → `List<SM>` - Get SMs active at specific time
10. **countSMs** → `long` - Count total SMs

**Query Tools - SMs (by Name) - PREFERRED:**
11. **getSMByName** → `SM` - Find SM by name (e.g., "SM1", "SM10")
12. **getSMsForEMByName** → `List<SM>` - Get SMs for EM specified by name

**Query Tools - CMs (by ID):**
13. **getCMById** → `CM` - Get CM by ID
14. **getCMsForSM** → `List<CM>` - Get CMs for SM by SM ID
15. **getAllCMs** → `List<CM>` - Get all CMs
16. **getActiveCMsAt** → `List<CM>` - Get CMs active at specific time
17. **countCMs** → `long` - Count total CMs

**Query Tools - CMs (by Name) - PREFERRED:**
18. **getCMByName** → `CM` - Find CM by name (e.g., "CM1", "CM7")
19. **getCMsForSMByName** → `List<CM>` - Get CMs for SM specified by name

**Create Tools:**
20. **createEM** → `EM` - Create EM (with optional time bounds)
21. **createSM** → `SM` - Create SM (validates non-overlap)
22. **createCM** → `CM` - Create CM (validates constraints)

**Update Tools:**
23. **updateEM** → `EM` - Update EM name/time bounds
24. **updateSM** → `SM` - Update SM name/time range
25. **updateCM** → `CM` - Update CM name/time range

**Delete Tools:**
26. **deleteEM** → `String` - Delete EM and all its SMs/CMs
27. **deleteSM** → `String` - Delete SM and all its CMs
28. **deleteCM** → `String` - Delete CM

**Info Tools:**
29. **getTimelineStats** - Counts of EMs, SMs and CMs
30. **getServerInfo** - Information about the Timeline MCP server

**Display Config Tools (TimelineConfigTools.java)** - return a `TimelineConfigDTO` that the frontend applies. Each tool also records its result in the request's `ConfigCapture` (passed through Spring AI's `ToolContext`); `TimelineAIService` sends that config to the UI. The model does not retype the JSON, and any `CONFIG_START`/`CONFIG_END` block in a reply is stripped:
31. **configureTimelineDisplay** - Combined display settings
32. **filterTimelineByEntities** - Show only selected EMs/SMs/CMs
33. **filterTimelineByTimeRange** - Show only a time window
34. **highlightTimelineElements** - Highlight elements
35. **zoomTimeline** - Zoom to a level or time range
36. **resetTimelineConfig** - Reset to the default view
37. **createCustomTimelineConfig** - Build a custom configuration

**IMPORTANT**: When user says "EM1", "SM3", "CM7", use the *ByName tools, NOT the *ById tools!

#### Chat Session History

The AI service maintains **conversation history per session**, enabling context-aware follow-up questions:

```
Frontend → POST /api/ai/chat { message, sessionId }
                    ↓
         TimelineAIService
         - chatSessions: Map<sessionId, ChatSession>
         - Builds: SystemMessage + History + UserMessage
         - Calls LLM with tool callbacks
         - Stores exchange in history
                    ↓
         Response: { response, sessionId }
```

**Session Features:**
- **Max 20 messages** per session (FIFO trimming)
- **30-minute TTL** with automatic cleanup every 5 minutes
- **Clear button** in UI to reset conversation
- Sessions enable follow-ups like "tell me more about that EM"

#### Tool Calling Flow

```
User Query → AIController → TimelineAIService.chat(message, sessionId)
    ↓
Get/Create Session → Load conversation history
    ↓
Build Prompt with Messages (SystemMessage + History + UserMessage)
    ↓
Configure OpenAiChatOptions with:
  - .model(), .temperature(), .maxTokens()
  - .toolCallbacks() - registers the declarative tools from `MethodToolCallbackProvider`
    ↓
chatModel.call(prompt)
    ↓
LLM decides which tool(s) to call
    ↓
Spring AI resolves and invokes Java method via tool callback
    ↓
Tool queries TimelineService → Repository → Database
    ↓
Result returned to LLM → LLM generates response → User
    ↓
Store exchange in session history → Return ChatResult(response, sessionId)
```

**How Tool Registration Works (Spring AI 1.1.2):**
- `@Tool` methods live in `TimelineTools.java` and `TimelineConfigTools.java`; parameters are described with `@ToolParam`
- `McpServerConfiguration.timelineToolCallbackProvider()` builds one `MethodToolCallbackProvider` from both classes
- The Spring AI MCP Server Boot Starter discovers that bean and exposes the tools over MCP (SSE at `/sse`, messages at `/mcp/message`)
- `TimelineAIService` passes `toolCallbacks(...)` to `OpenAiChatOptions`

#### Key Files for AI Integration

- **`TimelineAIService.java`**: Main service with session-based chat history (max 20 messages, 30-min TTL)
- **`TimelineTools.java`**: Defines 30 data tools with `@Tool` + `@ToolParam` + logging
- **`TimelineConfigTools.java`**: Defines 7 display-config tools
- **`McpServerConfiguration.java`**: Builds the shared `ToolCallbackProvider`
- **`ChatClientConfiguration.java`**: RestClientCustomizer beans for OpenRouter headers and request timeout
- **`TimelineApplication.java`**: Main class with `@EnableScheduling` for session cleanup
- **`application-openrouter.yml` / `application-lmstudio.yml`**: AI config per profile (api-key, base-url, model, temperature=0.3, max-tokens, request timeout)

### OpenRouter Integration Pattern (CRITICAL)

**Problem Solved**: OpenRouter requires `HTTP-Referer` and `X-Title` headers, or returns HTTP 405.

**Solution**: Use `RestClientCustomizer` bean to inject headers globally:

```java
@Bean
public RestClientCustomizer openRouterHeaders(OpenRouterHeadersProperties properties) {
    return restClientBuilder -> {
        restClientBuilder.defaultHeader("HTTP-Referer", properties.referer());
        restClientBuilder.defaultHeader("X-Title", properties.title());
    };
}
```

**Why it works**: Spring Boot auto-applies `RestClientCustomizer` to ALL RestClient instances, including those created internally by Spring AI.

### Model Compatibility

**Function calling support required**:
- ✅ `openrouter/free` (current default; OpenRouter's router picks an available free model per request; tested 2026-12-04: 3 of 3 create-and-count runs passed)
- ✅ `nvidia/nemotron-3-ultra-550b-a55b:free` (tested 2026-12-04, same test passed)
- ✅ `nvidia/nemotron-3.5-super-vl:free` (tested 2026-12-04, same test passed)
- Paid OpenAI/Anthropic models with tool support should work (not tested)

**Free models disappear.** OpenRouter removes `:free` models without notice. Earlier defaults `xiaomi/mimo-v2-flash:free` and `stepfun/step-3.5-flash:free` are gone; the chat then returns HTTP 404 "no provider serves this model anymore". The `openrouter/free` router avoids this, because it does not depend on one model. The trade-off: the serving model can change between requests, so answer quality can vary. To pin a specific model, set `OPENAI_MODEL`; to find one, call `GET /api/models` and filter for `isFree` and `supportsTools`, then test with a create-and-count chat request.

### Dual Provider Support (OpenRouter + LMStudio)

The application supports two AI providers via **Spring profiles**:

| Provider | Profile | Description |
|----------|---------|-------------|
| **OpenRouter** | `openrouter` (default) | Cloud API, requires API key and special headers |
| **LMStudio** | `lmstudio` | Local server on localhost:1234, no auth required |

**Configuration Files:**
- `application.yml` - Common config (database, server)
- `application-openrouter.yml` - OpenRouter settings + headers enabled
- `application-lmstudio.yml` - LMStudio settings + headers disabled

**How it works:**
- `app.openrouter.enabled=true` → RestClientCustomizer adds HTTP-Referer/X-Title headers
- `app.openrouter.enabled=false` → No extra headers (required for LMStudio)

## Development Workflows

### 1. Starting the Application

**Option A: OpenRouter (Cloud) - Default**

Bash: `OPENAI_API_KEY="your-key" OPENAI_BASE_URL="https://openrouter.ai/api" OPENAI_MODEL="openrouter/free" mvn spring-boot:run`

PowerShell: `$env:OPENAI_API_KEY="your-key"; $env:OPENAI_BASE_URL="https://openrouter.ai/api"; $env:OPENAI_MODEL="openrouter/free"; mvn spring-boot:run`

**Option B: LMStudio (Local)**

1. Start LMStudio and load a function-calling model
2. Enable server on localhost:1234 in LMStudio

Bash: `SPRING_PROFILES_ACTIVE=lmstudio mvn spring-boot:run`

PowerShell: `$env:SPRING_PROFILES_ACTIVE="lmstudio"; mvn spring-boot:run`

**Option C: Custom Whisper Server URL**

Bash: `WHISPER_URL="http://my-whisper-server:8000" mvn spring-boot:run`

PowerShell: `$env:WHISPER_URL="http://my-whisper-server:8000"; mvn spring-boot:run`

**Frontend** (port 3000):
```bash
cd frontend && npm install && npm run dev
```

### 2. Adding New AI Tools

**Step-by-step**:

1. Add method to `TimelineService.java` (business logic)
2. Add a declarative tool to `TimelineTools.java`:
   ```java
   @Tool(name = "myFunction", description = "Function description for LLM")
   public MyResult myFunction(
       @ToolParam(required = true, description = "Parameter description") String param
   ) {
       return timelineService.myMethod(param);
   }
   ```
3. No extra registration is needed; `MethodToolCallbackProvider` exposes tools automatically.
4. Test via chat interface

**Note**: The `@Tool` name becomes the tool name exposed to the LLM.

### 3. Adding REST Endpoints

1. Add method to `TimelineController.java`
2. Use `TimelineService` for business logic
3. Add API call to `frontend/src/api.ts`
4. Use in React components

### 4. Modifying Domain Model

**CAUTION**: Changing EM, SM, or CM requires updates to:
- Domain classes (`domain/*.java`)
- Repositories (`repository/*.java`)
- Service layer (`TimelineService.java`)
- Frontend types (`frontend/src/types.ts`)
- API client (`frontend/src/api.ts`)
- AI system prompt (`TimelineAIService.java`)
- Data initializer (`DataInitializer.java`)

### 5. Testing Changes

**Backend**: `mvn test` or `mvn spring-boot:run` for manual testing

**Frontend**: `cd frontend && npm run build` (type check) or `cd frontend && npm run dev` (dev server)

**AI Integration**:
- Enable DEBUG logging in `application.yml`:
  ```yaml
  logging:
    level:
      org.springframework.ai: DEBUG
      com.kk.timeline.ai: DEBUG
  ```
- Test queries via chat panel
- Check logs for function invocations

## Key Conventions & Patterns

### 1. Transaction Management
- Use `@Transactional` on service methods
- Read-only queries: `@Transactional(readOnly = true)`
- Data modifications: `@Transactional` (default)

### 2. Error Handling
- Throw `IllegalArgumentException` for invalid input (e.g., entity not found)
- Throw `IllegalStateException` for business rule violations (e.g., overlapping SMs)
- AI service catches exceptions and returns user-friendly messages

### 3. Lombok Usage
- `@RequiredArgsConstructor` for constructor injection
- `@Slf4j` for logging
- Keep constructors implicit

### 4. Validation Pattern
```java
// Check for constraint violations BEFORE saving
List<SM> overlapping = smRepository.findOverlappingSMs(emId, startTime, endTime);
if (!overlapping.isEmpty()) {
    throw new IllegalStateException("Validation error message");
}
// Save if valid
return repository.save(em);
```

### 5. Frontend API Pattern
```typescript
// api.ts - centralize all API calls
export const timelineApi = {
  getAllEMs: () => axios.get('/api/timeline/ems'),
  createEM: (name: string) => axios.post('/api/timeline/ems', { name }),
  // ...
};

// Component usage
const data = await timelineApi.getAllEMs();
```

### 6. Time Handling
- **Always use `Instant`** for time values (not `LocalDateTime`)
- **Format**: ISO-8601 (`2024-01-01T10:00:00Z`)
- **Frontend**: Convert to `HH:MM:SS` for display
- **AI**: System prompt explains time scale to LLM

## Recent Changes & Important Notes

### Time Scale Update (2024-12-28)
- ✅ Changed from day-scale to minute/second precision
- ✅ Updated test data: 5-45 minute durations per entity
- ✅ CMs can now extend beyond SM boundaries (30% probability)
- ✅ Frontend displays `HH:MM:SS` format
- ✅ AI system prompt updated to reflect new constraints

**Impact**: All existing documentation references to "days" should be interpreted as "minutes/seconds" in current implementation.

### Spring AI Version
- **Current**: Spring AI 1.1.2 (stable release)
- **Note**: Function calling API is stable and production-ready
- **Core Package**: `org.springframework.ai.chat.model.ChatModel`
- **Key Classes**:
  - `ChatModel` - Main interface for chat interactions
  - `Prompt` - Wraps messages and options
  - `SystemMessage`, `UserMessage` - Message types
  - `ChatResponse` - Contains LLM response
  - `OpenAiChatOptions` - Configure model, temperature, functions
- **Function Calling**: `@Tool` methods exposed through `MethodToolCallbackProvider` (see AI Integration Architecture)

### OpenRouter Configuration
- **Headers required**: HTTP-Referer, X-Title
- **Error if missing**: HTTP 405 Method Not Allowed
- **Solution**: RestClientCustomizer pattern (see AI Integration section)

## Common Pitfalls & How to Avoid Them

### 1. Violating SM Non-Overlap Constraint
❌ **Wrong**: Creating SM2 that overlaps with SM1 for same EM
```java
// EM1 has SM1: [10:00 - 10:10]
createSM(1L, "SM2", "10:05", "10:15");  // FAILS
```

✅ **Correct**: Ensure contiguous, non-overlapping intervals
```java
createSM(1L, "SM2", "10:10", "10:20");  // OK
```

### 2. Function Name Mismatches
❌ **Wrong**: Using unclear or generic bean names
```java
@Tool(name = "getData", description = "Get data")
public List<EM> getData() { ... }  // Unclear name
```

✅ **Correct**: Use descriptive tool names
```java
@Tool(name = "getAllEMs", description = "Get all EMs in the timeline system")
public List<EMDTO> getAllEMs() { ... }  // Clear, specific name
```

**Note**: The @Tool name becomes the function name exposed to the LLM. Use clear, consistent naming.

### 3. Incorrect Time Format
❌ **Wrong**: Using LocalDateTime or formatted strings
```java
Instant time = Instant.parse("2024-01-01 10:00:00");  // FAILS
```

✅ **Correct**: Use ISO-8601 format
```java
Instant time = Instant.parse("2024-01-01T10:00:00Z");  // OK
```

### 4. Missing OpenRouter Headers
❌ **Wrong**: Making direct OpenAI API calls without RestClientCustomizer
```java
RestTemplate restTemplate = new RestTemplate();
// Missing HTTP-Referer and X-Title → HTTP 405
```

✅ **Correct**: Use ChatModel which has customizer applied
```java
chatModel.call(prompt);  // RestClientCustomizer automatically adds headers
```

### 5. Mutating Domain Objects Without Transactions
❌ **Wrong**: Direct repository operations in controller
```java
@PostMapping("/ems")
public EM create(@RequestBody String name) {
    return emRepository.save(new EM(name));  // BAD
}
```

✅ **Correct**: Always use service layer with @Transactional
```java
@PostMapping("/ems")
public EM create(@RequestBody String name) {
    return timelineService.createEM(name);  // GOOD
}
```

## Testing Strategies

### Manual Testing Checklist

**Backend**:
- [ ] `mvn clean install` builds successfully
- [ ] `mvn spring-boot:run` starts without errors
- [ ] H2 console accessible at `http://localhost:8080/h2-console`
- [ ] `/api/timeline/ems` returns JSON (empty unless `app.data.init-sample-data=true` or the live feed runs)

**Frontend**:
- [ ] `npm run build` completes without type errors
- [ ] `npm run dev` starts on port 3000
- [ ] Timeline graph renders with EMs/SMs/CMs
- [ ] Chat panel sends and receives messages

**AI Integration**:
- [ ] Query "Show me all EMs" returns the current EMs
- [ ] Query "What SMs does EM1 have?" calls getSMsForEMByName (uses name lookup)
- [ ] Command "Create an EM called EM9" creates new EM
- [ ] Logs show function calls: `Processing chat message with function calling`

### Example Test Queries

**System Tools:**
```
"What is the current date and time?"
"What's today's date?"
```

**EM Queries (uses name-based lookup):**
```
"Show me all EMs"
"How many EMs are there?"
"Get EM1"          // Uses getEMByName, NOT getEMById
"Find EM3"         // Uses getEMByName
"Count all EMs"
```

**SM Queries (uses name-based lookup):**
```
"Show me all SMs"
"What SMs does EM1 have?" // Uses getSMsForEMByName
"Get SM5"                  // Uses getSMByName
"How many SMs are there?"
"What SM was active for EM1 at 10:30?"
```

**CM Queries (uses name-based lookup):**
```
"Show me all CMs"
"What CMs does SM1 have?"  // Uses getCMsForSMByName
"Get CM7"                   // Uses getCMByName
"What CM was active for SM3 at 10:15?"
```

**Create Operations:**
```
"Create a new EM called EM9"
"Add an SM to EM1 from 2026-01-02T15:00:00Z to 2026-01-02T15:30:00Z"
"Create a CM for SM5 from 11:05 to 11:25"
```

**Update Operations:**
```
"Rename EM1 to MainProduction"
"Update SM3's name to Initialization"
"Change CM5's end time to 15:30"
```

**Delete Operations:**
```
"Delete EM8"    // Uses getEMByName first, then deleteEM
"Remove SM15"   // Uses getSMByName first, then deleteSM
"Delete CM20"   // Uses getCMByName first, then deleteCM
```

**Follow-up Conversations (uses session history):**
```
User: "Show me EM1"
Assistant: "EM1 (ID: 1) runs from 2026-01-02T10:00:00Z..."

User: "What SMs does it have?" // "it" refers to EM1 from context
Assistant: "EM1 has 3 SMs..."

User: "Tell me about the first one"  // context-aware
Assistant: "SM1 runs from 10:00 to 10:15..."
```

**Validation tests** (should fail gracefully):
```
"Create an SM for EM1 that overlaps with SM1" // Explains non-overlap constraint
"Add a CM to SM1 that starts before SM1"      // Explains start time rule
```

## Environment Configuration

### Environment Variables

| Variable | Default | Description |
|----------|---------|-------------|
| `OPENAI_API_KEY` | (required) | API key for OpenRouter or LLM provider |
| `OPENAI_BASE_URL` | `https://openrouter.ai/api` | LLM API base URL |
| `OPENAI_MODEL` | `openrouter/free` | Model to use |
| `WHISPER_URL` | `http://localhost:8000` | Whisper server address |
| `WHISPER_MODEL` | `Systran/faster-whisper-small` | Speech model |
| `WHISPER_ENABLED` | `true` | Enable/disable speech |
| `WHISPER_API_KEY` | `OPENAI_API_KEY` | Whisper API key |
| `WHISPER_CONVERT_TO_WAV` | `true` | Convert WebM/Opus to WAV with ffmpeg |
| `LMSTUDIO_MODEL` | `liquid/lfm2.5-1.2b` | Model for the `lmstudio` profile |

**Oneliners:**

Bash: `OPENAI_API_KEY="sk-or-v1-..." OPENAI_BASE_URL="https://openrouter.ai/api" mvn spring-boot:run`

PowerShell: `$env:OPENAI_API_KEY="sk-or-v1-..."; $env:OPENAI_BASE_URL="https://openrouter.ai/api"; mvn spring-boot:run`

### application.yml Configuration

```yaml
spring:
  ai:
    openai:
      api-key: ${OPENAI_API_KEY:your-api-key-here}
      base-url: ${OPENAI_BASE_URL:https://openrouter.ai/api}
      chat:
        options:
          model: ${OPENAI_MODEL:openrouter/free}
          temperature: 0.3
          max-tokens: 5000

app:
  speech:
    enabled: ${WHISPER_ENABLED:true}
    whisper-url: ${WHISPER_URL:http://localhost:8000}
    model: ${WHISPER_MODEL:Systran/faster-whisper-small}
  openrouter:
    referer: https://github.com/timeline-viewer
    title: Timeline Viewer
```

## API Reference

### Timeline REST Endpoints

**Base URL**: `http://localhost:8080/api/timeline`

| Method | Endpoint | Description |
|--------|----------|-------------|
| GET | `/ems` | Get all EMs with SMs and CMs |
| GET | `/ems/{id}` | Get specific EM |
| POST | `/ems` | Create EM (body: `{"name": "EM9"}`) |
| GET | `/sms/{id}` | Get SM by ID |
| POST | `/sms` | Create SM |
| GET | `/cms/{id}` | Get CM by ID |
| POST | `/cms` | Create CM |

### AI Endpoints

| Method | Endpoint | Description |
|--------|----------|-------------|
| POST | `/api/ai/chat` | Chat with AI (body: `{"message": "...", "sessionId": "..."}`) |
| DELETE | `/api/ai/chat/session/{sessionId}` | Clear chat session history |

### Speech-to-Text Endpoints

| Method | Endpoint | Description |
|--------|----------|-------------|
| POST | `/api/speech/transcribe` | Transcribe audio (multipart: file, language) |
| GET | `/api/speech/health` | Check Whisper service availability |

### Live Feed Endpoints

| Method | Endpoint | Description |
|--------|----------|-------------|
| GET | `/api/timeline/live/stream` | SSE stream of live events |
| POST | `/api/timeline/live/start` | Start the generator |
| POST | `/api/timeline/live/stop` | Stop the generator |
| POST | `/api/timeline/live/reset` | Reset generated data |
| GET | `/api/timeline/live/status` | Generator status |
| PUT | `/api/timeline/live/speed` | Set speed multiplier |

### MCP Server Endpoints

| Method | Endpoint | Description |
|--------|----------|-------------|
| GET | `/sse` | MCP SSE transport (37 tools, 4 resources, 8 resource templates, 8 prompts) |
| POST | `/mcp/message` | MCP message endpoint |

### Model Endpoints

| Method | Endpoint | Description |
|--------|----------|-------------|
| GET | `/api/models` | Get current model + available models |
| GET | `/api/models/available` | Get available models only |
| POST | `/api/models/select` | Select model (body: `{"modelId": "..."}`) |
| POST | `/api/models/refresh` | Refresh available models cache |

**Example - New conversation**:
```bash
curl -X POST http://localhost:8080/api/ai/chat \
  -H "Content-Type: application/json" \
  -d '{"message": "Show me all EMs"}'
# Returns: {"response": "...", "sessionId": "abc-123"}
```

**Example - Continue conversation**:
```bash
curl -X POST http://localhost:8080/api/ai/chat \
  -H "Content-Type: application/json" \
  -d '{"message": "What SMs does it have?", "sessionId": "abc-123"}'
```

**Example - Clear session**:
```bash
curl -X DELETE http://localhost:8080/api/ai/chat/session/abc-123
```

## Dependencies & Versions

### Backend (pom.xml)
- Spring Boot: 3.5.9
- Spring AI: 1.1.2 (stable)
- Java: 21
- Database: H2 (runtime)
- Lombok: (optional, compile-time)

### Frontend (package.json)
- React: 18
- TypeScript: 5
- Vite: 5
- Axios: (latest)
- lucide-react: icons

## Documentation Files Reference

- **README.md**: High-level overview, setup instructions
- **QUICKSTART.md**: Step-by-step setup guide
- **docs/ARCHITECTURE.md**: Architecture and design document
- **DESIGN.md**: Visual design system (tokens, components), written by the Impeccable skill
- **PRODUCT.md**: Product context (users, purpose, constraints) for UI work
- **PLANNING.md**: Jira-style breakdown with story-point estimates
- **TROUBLESHOOTING.md**: Common issues and solutions
- **AGENTS.md**: Repository guidelines for coding agents
- **docs/backend/**, **docs/frontend/**: Detailed per-layer docs
- **docs/MCP_INTEGRATION.md**: MCP server details
- **docs/LIVE_TIMELINE_GENERATION.md**: Live feed generator
- **docs/FOR[kerem].md**: Plain-language project story and lessons
- **CLAUDE.md** (this file): AI assistant guide

## Best Practices for AI Assistants

### When Modifying Code

1. **Read first**: Always read files before modifying them
2. **Understand constraints**: Review domain model rules in this document
3. **Check tests**: Run `mvn test` after changes
4. **Validate business logic**: Ensure changes don't violate SM/CM constraints
5. **Update related files**: If changing domain model, update all dependent files
6. **Test AI integration**: Verify function calling still works after changes

### When Helping Users

1. **Reference line numbers**: Use `file:line` format (e.g., `TimelineService.java:89`)
2. **Explain constraints**: Always mention business rules when relevant
3. **Suggest safe patterns**: Follow existing patterns in codebase
4. **Warn about pitfalls**: Reference "Common Pitfalls" section
5. **Test before confirming**: Verify changes work before marking complete

### When Adding Features

1. **Check existing patterns**: Review similar features first
2. **Follow layers**: Controller → Service → Repository
3. **Add AI tool if needed**: Update TimelineTools.java
4. **Update frontend if needed**: Modify types.ts, api.ts, components
5. **Document changes**: Update relevant .md files

## Troubleshooting Quick Reference

| Issue | Likely Cause | Solution |
|-------|--------------|----------|
| HTTP 405 from OpenRouter | Missing headers | Check RestClientCustomizer bean |
| Functions not called | Model doesn't support it | Use GPT-3.5-turbo or better |
| Overlapping SM error | Validation constraint | Ensure SMs are contiguous |
| CM validation error | Starts before SM | Ensure CM.startTime >= SM.startTime |
| Frontend connection error | Backend not running | Start backend on port 8080 |
| Build fails | Dependency issue | `mvn clean install` |
| Type errors | Frontend out of sync | Check types.ts matches backend DTOs |
| "EM1 not found" | Wrong lookup | Use getEMByName (by name), not getEMById |

## Git Workflow

### Branches
- **Main branch**: `master`
- Create a feature branch for each change

### Commit Guidelines
1. Write clear, descriptive commit messages
2. Reference issue/task if applicable
3. Test before committing
4. Push to designated branch only

## Support & Resources

### Internal Documentation
- All .md files in repository root
- Code comments in service layer
- JavaDoc (if present)

### External Resources
- [Spring AI Docs](https://docs.spring.io/spring-ai/reference/)
- [Spring Boot Docs](https://docs.spring.io/spring-boot/docs/current/reference/htmlsingle/)
- [OpenRouter API](https://openrouter.ai/docs)
- [React Docs](https://react.dev/)
- [TypeScript Docs](https://www.typescriptlang.org/docs/)

---

**Last Updated**: 2026-12-07
**AI Assistant**: Claude Code
**Version**: 3.6

### Changelog
- **v3.6** (2026-12-07):
  - GitHub Codespaces dev container (`.devcontainer/`): Java 21 + Node 22, starts backend and Vite when you open the codespace (`postAttachCommand`), asks for the `OPENAI_API_KEY` secret
  - Vite `allowedHosts` also allows `.app.github.dev` (Codespaces forwarded ports)
- **v3.5** (2026-12-05):
  - Examples, system prompts, tool descriptions and docs use EM1-style names, the names that `LiveTimelineGenerator` and `DataInitializer` create
- **v3.4** (2026-12-04):
  - Audit fixes: memoized `EMRow` rows (completed rows skip the clock redraw; hover reads `data-path`, no row redraw), tap-to-pin tooltip with marker buttons for touch, hover styles only on hover-capable devices
  - Type in rem, breakpoints in em, side columns in rem; SVG graph text stays px; text controls use `min-height`
  - Added `frontend/public/favicon.svg` and the `--ink-wash` token
  - Service graph draws only the rows in the scroll viewport (+10 rows, `OVERSCAN_ROWS`); all `:hover` rules under `@media (hover: hover)`
- **v3.3** (2026-12-04):
  - AI view commands: config tools hand their result to the UI through `ConfigCapture` in the `ToolContext`; the model no longer retypes the config JSON. Fixes the raw `CONFIG_START` block in replies when a model wrote malformed JSON
  - Config blocks are always stripped from replies; session history stores the clean text
  - Added `TimelineAIServiceConfigTest` (6 tests)
- **v3.2** (2026-12-04):
  - UI redesign (railway timetable): new `TimetableLedger`, `timeFormat.ts`, `useNow`; removed unused `TimelineGraph`
  - Root `DESIGN.md` is now the visual design system; the architecture doc moved to `docs/ARCHITECTURE.md`; added `PRODUCT.md`
  - Frontend treats backend `DisplayConfig.defaults()` values as "not set" (`withoutBackendDefaults` in `types.ts`)
- **v3.1** (2026-12-04):
  - Default OpenRouter model changed to the `openrouter/free` router (old default `stepfun/step-3.5-flash:free` was removed from OpenRouter)
  - 37 tools (30 data + 7 display config); tool provider now lives in `McpServerConfiguration`
  - Added `mcp/` and `live/` packages to the structure; removed deleted `ToolCallbackConfig`
  - Sample data is off by default; documented live endpoints and new env variables
  - Removed references to deleted docs
- **v3.0** (2026-01-10):
  - Renamed Entity → EM, removed "entity" terminology
  - Renamed tables: entities → ems, state_machines → sms, concurrent_modes → cms
  - Added name-based lookup tools (getEMByName, getSMByName, getCMByName, getSMsForEMByName, getCMsForSMByName)
  - When user says "E1", "SM3", "CM7", these refer to NAME field, not ID
  - Updated 29 total tools (up from 24)
- **v2.0** (2026-01-02): Added 24 tools (up from 7), session-based chat history, comprehensive CRUD operations
- **v1.1** (2026-01-01): Initial Spring AI 1.1.2 integration with declarative tools
