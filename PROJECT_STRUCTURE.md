# Project Structure

```
t.timeline/
│
├── src/main/java/com/kk/timeline/
│   ├── TimelineApplication.java          # Spring Boot main class
│   │
│   ├── domain/                            # Domain entities (JPA)
│   │   ├── E.java                        # Entity - top-level tracked object
│   │   ├── SM.java                       # State Machine - time intervals
│   │   ├── CM.java                       # Concurrent Mode - nested intervals
│   │   └── S.java                        # Sensor data (not used in UI)
│   │
│   ├── repository/                        # Spring Data JPA repositories
│   │   ├── ERepository.java
│   │   ├── SMRepository.java
│   │   ├── CMRepository.java
│   │   └── SRepository.java
│   │
│   ├── service/                           # Business logic layer
│   │   └── TimelineService.java          # CRUD operations + validation
│   │
│   ├── ai/                                # AI integration layer
│   │   ├── TimelineTools.java            # Declarative @Tool definitions
│   │   ├── ToolCallbackConfig.java       # ToolCallbackProvider wiring for the chat model
│   │   └── TimelineAIService.java        # LLM integration with tool calling
│   │
│   ├── dto/                               # Data Transfer Objects
│   │   └── TimelineDTO.java              # Request/response DTOs
│   │
│   ├── controller/                        # REST API controllers
│   │   ├── TimelineController.java       # Timeline CRUD endpoints
│   │   └── AIController.java             # AI chat endpoint
│   │
│   └── config/                            # Configuration classes
│       └── DataInitializer.java          # Test data initialization
│
├── src/main/resources/
│   └── application.properties            # Spring Boot configuration
│
├── frontend/                              # React + TypeScript frontend
│   ├── src/
│   │   ├── main.tsx                      # React entry point
│   │   ├── App.tsx                       # Main application component
│   │   ├── App.css                       # Main application styles
│   │   ├── index.css                     # Global styles
│   │   ├── types.ts                      # TypeScript type definitions
│   │   ├── api.ts                        # Backend API client (Axios)
│   │   │
│   │   └── components/                   # React components
│   │       ├── TimelineGraph.tsx         # SVG timeline visualization
│   │       ├── TimelineGraph.css
│   │       ├── ChatPanel.tsx             # AI chat interface
│   │       └── ChatPanel.css
│   │
│   ├── index.html                        # HTML template
│   ├── vite.config.ts                    # Vite configuration
│   ├── tsconfig.json                     # TypeScript configuration
│   ├── tsconfig.node.json                # TypeScript config for Vite
│   └── package.json                      # npm dependencies
│
├── pom.xml                                # Maven configuration
├── README.md                              # Main documentation
├── QUICKSTART.md                          # Quick start guide
├── PROJECT_STRUCTURE.md                   # This file
├── .gitignore                             # Git ignore rules
│
└── Scripts (Windows)
    ├── setup-env.bat                     # Environment setup wizard
    ├── run-backend.bat                   # Start Spring Boot app
    └── run-frontend.bat                  # Start React dev server
```

## Component Interactions

### Backend Flow

```
HTTP Request
    ↓
Controller (TimelineController / AIController)
    ↓
Service (TimelineService / TimelineAIService)
    ↓
Repository (JPA Repository)
    ↓
Database (H2 in-memory)
```

### AI Tool Calling Flow

```
User Message
    ↓
AIController.chat()
    ↓
TimelineAIService.chat()
    ↓
Spring AI ChatModel (with FunctionCallbacks)
    ↓
LLM (OpenRouter / Company LLM)
    ↓
[If tool call needed]
    ↓
Spring AI invokes TimelineTools callback
    ↓
TimelineService.method() (via TimelineTools)
    ↓
Repository query
    ↓
Return result to LLM
    ↓
LLM generates final response
    ↓
Return to user
```

### Frontend Data Flow

```
User Interaction
    ↓
React Component (App / TimelineGraph / ChatPanel)
    ↓
API Call (api.ts using Axios)
    ↓
Backend REST API
    ↓
Response
    ↓
Update React State
    ↓
Re-render UI
```

## Key Files Explained

### Domain Layer

- **E.java**: Represents an entity being tracked. Has a unique name and ID.
- **SM.java**: State machine with start/end times. Must not overlap with other SMs for the same entity.
- **CM.java**: Concurrent mode that must be fully contained within its parent SM.
- **S.java**: Sensor data points (not used in current UI implementation).

### Service Layer

- **TimelineService.java**:
  - Validates business rules (no overlapping SMs, CMs within SM bounds)
  - Provides CRUD operations
  - Used by both REST controllers and AI tools

### AI Integration

- **TimelineTools.java**:
  - Declares the 7 Spring AI tools with `@Tool`
  - Defines input parameters with `@ToolParam`
  - Serves as the single source for tool callbacks used by `TimelineAIService`

- **ToolCallbackConfig.java**:
  - Builds a `ToolCallbackProvider` from `TimelineTools`
  - Supplies tool callbacks to the chat options

- **TimelineAIService.java**:
  - Implements the tool calling loop
  - Handles conversation with LLM
  - Executes tool calls via Spring AI

### Frontend Components

- **App.tsx**: Main component that orchestrates the UI
- **TimelineGraph.tsx**: Renders SVG timeline visualization
- **ChatPanel.tsx**: Interactive chat interface with the AI

## Data Flow Example: Creating a New Entity via AI

1. User types: "Create a new entity called E3"
2. ChatPanel sends message to `/api/ai/chat`
3. AIController calls TimelineAIService
4. TimelineAIService sends prompt to LLM with tool definitions
5. LLM decides to call `createEntity` tool with parameter `name: "E3"`
6. Spring AI invokes the registered callback
7. TimelineTools delegates to TimelineService.createEntity("E3")
8. TimelineService saves new entity to database
9. Result returned to LLM
10. LLM generates human-readable response
11. Response sent back to frontend
12. ChatPanel displays response
13. App refreshes timeline data
14. TimelineGraph re-renders with new entity

## Technology Stack Details

### Backend
- **Spring Boot 3.5.9**: Web framework
- **Spring AI 1.1.2 (stable)**: LLM integration with function calling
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
2. Add a declarative tool method in `TimelineTools.java` and annotate parameters with `@ToolParam` as needed
3. Tool is automatically available to LLM

### Add a new REST endpoint

1. Add method to `TimelineController.java`
2. Add corresponding method to `TimelineService.java` if needed
3. Add API call to `frontend/src/api.ts`
4. Use in React components

### Modify the timeline visualization

1. Edit `TimelineGraph.tsx` for layout changes
2. Edit `TimelineGraph.css` for styling changes
3. Update types in `types.ts` if data structure changes

## Configuration Files

- **pom.xml**: Maven dependencies and build configuration
- **application.properties**: Spring Boot settings, database, and AI configuration
- **vite.config.ts**: Frontend dev server and build settings
- **tsconfig.json**: TypeScript compiler options

## Environment Variables

Required for backend:
- `OPENAI_API_KEY`: Your LLM API key
- `OPENAI_BASE_URL`: LLM endpoint (default: https://openrouter.ai/api/v1)
- `OPENAI_MODEL`: Model name (default: qwen/qvq-72b-preview)
