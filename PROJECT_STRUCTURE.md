# Project Structure

```
t.timeline/
|-- src/main/java/com/kk/timeline/
|   |-- TimelineApplication.java          # Spring Boot main class
|   |-- controller/                       # REST API controllers
|   |   |-- TimelineController.java       # EM/SM/CM CRUD endpoints
|   |   |-- AIController.java             # AI chat endpoint
|   |   |-- LiveTimelineController.java   # Live feed endpoints (SSE + controls)
|   |-- service/                          # Business logic layer
|   |   |-- TimelineService.java          # CRUD operations + validation
|   |-- live/                             # Live feed generation
|   |   |-- LiveTimelineGenerator.java    # EM/SM/CM generation + SSE
|   |   |-- LiveEvent.java                # SSE event payloads
|   |   |-- LiveStatus.java               # Live feed status snapshot
|   |-- ai/                               # AI integration layer
|   |   |-- TimelineTools.java            # Declarative @Tool definitions
|   |   |-- TimelineConfigTools.java      # AI tools for timeline view config
|   |   |-- ToolCallbackConfig.java       # ToolCallbackProvider wiring
|   |   |-- TimelineAIService.java        # LLM integration with tool calling
|   |-- mcp/                              # In-process MCP server
|   |   |-- McpController.java
|   |   |-- McpDispatcher.java
|   |   |-- McpModels.java
|   |   |-- McpPromptProvider.java
|   |   |-- McpSchemas.java
|   |   |-- McpToolRegistry.java
|   |-- dto/                              # Data Transfer Objects
|   |   |-- TimelineDTO.java              # Request/response DTOs
|   |   |-- TimelineConfigDTO.java        # AI timeline config schema
|   |-- domain/                           # Domain entities (JPA)
|   |   |-- EM.java                       # Entity - top-level tracked object
|   |   |-- SM.java                       # State Machine - time intervals
|   |   |-- CM.java                       # Concurrent Mode - nested intervals
|   |   |-- S.java                        # Sensor data (not used in UI)
|   |-- repository/                       # Spring Data JPA repositories
|   |   |-- EMRepository.java
|   |   |-- SMRepository.java
|   |   |-- CMRepository.java
|   |   |-- SRepository.java
|   |-- config/                           # Configuration classes
|   |   |-- ChatClientConfiguration.java
|   |   |-- RestClientConfig.java
|   |   |-- OpenRouterHeaderInterceptor.java
|   |   |-- OpenRouterHeadersProperties.java
|   |   |-- JacksonConfig.java
|   |   |-- DataInitializer.java          # Optional sample data seed
|-- src/main/resources/
|   |-- application.yml                   # Base Spring Boot configuration
|   |-- application-openrouter.yml        # OpenRouter profile
|   |-- application-lmstudio.yml          # LMStudio profile
|   |-- prompts/
|       |-- system-prompt-openrouter.txt
|       |-- system-prompt-lmstudio.txt
|-- frontend/                             # React + TypeScript frontend
|   |-- src/
|   |   |-- main.tsx                      # React entry point
|   |   |-- App.tsx                       # Main application component
|   |   |-- App.css                       # Main application styles
|   |   |-- index.css                     # Global styles
|   |   |-- types.ts                      # TypeScript type definitions
|   |   |-- api.ts                        # Backend API client (Axios)
|   |   |-- hooks/
|   |   |   |-- useLiveFeed.ts            # SSE hook
|   |   |-- components/                   # React components
|   |   |   |-- ConfigurableTimeline.tsx  # SVG timeline visualization (configurable)
|   |   |   |-- LiveControlPanel.tsx      # Live feed controls
|   |   |   |-- LiveControlPanel.css
|   |   |   |-- ChatPanel.tsx             # AI chat interface
|   |   |   |-- ChatPanel.css
|   |   |   |-- TimelineGraph.tsx         # Legacy timeline visualization
|   |   |   |-- TimelineGraph.css
|   |-- index.html                        # HTML template
|   |-- vite.config.ts                    # Vite configuration
|   |-- tsconfig.json                     # TypeScript configuration
|   |-- tsconfig.node.json                # TypeScript config for Vite
|   |-- package.json                      # npm dependencies
|-- pom.xml                               # Maven configuration
|-- README.md                             # Main documentation
|-- QUICKSTART.md                         # Quick start guide
|-- PROJECT_STRUCTURE.md                  # This file
|-- docs/                                 # Design documentation
|-- setup-env.bat                         # Environment setup wizard
|-- run-backend.bat                       # Start Spring Boot app
|-- run-frontend.bat                      # Start React dev server
```

## Component Interactions

### Backend Flow

```
HTTP Request
  -> Controller (TimelineController / AIController / LiveTimelineController)
  -> Service (TimelineService / LiveTimelineGenerator / TimelineAIService)
  -> Repository (JPA Repository)
  -> Database (H2 in-memory)
```

### Live Feed Flow

```
Client connects to /api/timeline/live/stream (SSE)
  -> LiveTimelineGenerator.subscribe()
  -> LiveTimelineGenerator.broadcastEvent(...)
  -> EventSource receives LiveEvent JSON
  -> App updates EM/SM/CM state
```

### AI Tool Calling Flow

```
User Message
  -> AIController.chat()
  -> TimelineAIService.chat()
  -> Spring AI ChatModel (with tool callbacks)
  -> LLM (OpenRouter / LMStudio)
  -> [If tool call needed]
  -> Spring AI invokes TimelineTools callback
  -> TimelineService.method()
  -> Repository query
  -> Return result to LLM
  -> LLM generates final response
```

### Frontend Data Flow

```
User Interaction
  -> React Component (App / ConfigurableTimeline / ChatPanel / LiveControlPanel)
  -> API Call (api.ts using Axios or EventSource)
  -> Backend REST API / SSE
  -> Update React State
  -> Re-render UI
```

## Key Files Explained

### Domain Layer

- **EM.java**: Represents an entity being tracked. Has a unique name and ID.
- **SM.java**: State machine with start/end times. Must not overlap with other SMs for the same EM.
- **CM.java**: Concurrent mode that must start at or after its parent SM start time.
- **S.java**: Sensor data points (not used in current UI implementation).

### Service Layer

- **TimelineService.java**:
  - Validates business rules (no overlapping SMs, CM starts after SM start)
  - Provides CRUD operations
  - Used by REST controllers, AI tools, and live generation

### Live Feed

- **LiveTimelineGenerator.java**:
  - Generates EM/SM/CM data over compressed time
  - Broadcasts events via SSE
  - Tracks and deletes live-generated entities on reset

- **LiveTimelineController.java**:
  - SSE endpoint `/api/timeline/live/stream`
  - Control endpoints for start/stop/reset/speed

### AI Integration

- **TimelineTools.java**:
  - Declarative `@Tool` methods with `@ToolParam` metadata
  - Delegates to `TimelineService`

- **TimelineConfigTools.java**:
  - Produces `TimelineConfigDTO` to reconfigure the UI

- **TimelineAIService.java**:
  - Implements the tool calling loop
  - Handles conversation history and config extraction

### Frontend Components

- **App.tsx**: Main component that orchestrates the UI
- **ConfigurableTimeline.tsx**: Renders SVG timeline visualization
- **LiveControlPanel.tsx**: Live feed controls (start/stop/reset/speed)
- **ChatPanel.tsx**: Interactive chat interface with the AI

## Data Flow Example: Creating a New EM via AI

1. User types: "Create a new entity called E3"
2. ChatPanel sends message to `/api/ai/chat`
3. AIController calls TimelineAIService
4. TimelineAIService sends prompt to LLM with tool definitions
5. LLM decides to call `createEM` tool with parameter `name: "E3"`
6. Spring AI invokes the registered callback
7. TimelineTools delegates to `TimelineService.createEM("E3")`
8. TimelineService saves new EM to database
9. Result returned to LLM
10. LLM generates human-readable response
11. Response sent back to frontend
12. ChatPanel displays response
13. App refreshes timeline data
14. ConfigurableTimeline re-renders with new EM

## Technology Stack Details

### Backend
- **Spring Boot 3.5.9**: Web framework
- **Spring AI 1.1.2**: LLM integration with tool calling
- **Spring Data JPA**: Database abstraction
- **H2 Database**: In-memory database for development
- **Lombok**: Reduces boilerplate code
- **Java 21**: Programming language

### Frontend
- **React 18**: UI framework
- **TypeScript 5**: Type-safe JavaScript
- **Vite 5**: Fast build tool and dev server
- **Axios**: HTTP client
- **SVG**: Native browser graphics for timeline visualization

## Adding New Features

### Add a new AI tool

1. Add method to `TimelineService.java`
2. Add a declarative tool method in `TimelineTools.java` and annotate parameters with `@ToolParam`
3. Tool is automatically available to the LLM

### Add a new REST endpoint

1. Add method to `TimelineController.java`
2. Add corresponding method to `TimelineService.java` if needed
3. Add API call to `frontend/src/api.ts`
4. Use in React components

### Modify the timeline visualization

1. Edit `ConfigurableTimeline.tsx` for layout changes
2. Update relevant CSS in `App.css` and component styles
3. Update types in `types.ts` if the data structure changes

## Configuration Files

- **pom.xml**: Maven dependencies and build configuration
- **application.yml**: Spring Boot settings and base profile defaults
- **application-openrouter.yml**: OpenRouter profile config
- **application-lmstudio.yml**: LMStudio profile config
- **vite.config.ts**: Frontend dev server and build settings
- **tsconfig.json**: TypeScript compiler options

## Environment Variables

Required for AI chat:
- `OPENAI_API_KEY`: LLM API key
- `OPENAI_BASE_URL`: LLM endpoint (default: https://openrouter.ai/api)
- `OPENAI_MODEL`: Model name (default: xiaomi/mimo-v2-flash:free)

Optional:
- `SPRING_PROFILES_ACTIVE`: `openrouter` (default) or `lmstudio`
- `APP_DATA_INIT_SAMPLE_DATA`: Set to `true` to seed demo data
