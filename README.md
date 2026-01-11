# Timeline Viewer with AI Integration

An AI-powered timeline graph UI for tracking hierarchical state machines and concurrent modes with in-company LLM integration.

## Features

- **Hierarchical State Machine Tracking**: Track entities (E), state machines (SM), and concurrent modes (CM)
- **Timeline Visualization**: Interactive SVG-based timeline graph showing temporal relationships
- **AI Assistant**: Chat with an LLM to query and manipulate timeline data using natural language
- **Conversation History**: Session-based chat maintains context for follow-up questions
- **24 AI Tools**: Query, create, update, and delete operations via Spring AI function calling
- **OpenRouter Support**: Compatible with OpenRouter API for accessing various LLM models
- **MCP Server**: In-process MCP endpoint at `POST /mcp` exposing the same tools for external agents

## Architecture

### Backend (Spring Boot)

- **Domain Models**: E, SM, CM, S entities with JPA persistence
- **Repositories**: Spring Data JPA repositories for data access
- **Services**: `TimelineService` for business logic
- **AI Integration**:
  - `TimelineTools`: Declarative `@Tool` methods that invoke `TimelineService`
  - `TimelineAIService`: Implements tool calling loop with Spring AI
- **REST API**: Controllers for timeline data and AI chat

### Frontend (React + TypeScript)

- **Timeline Graph**: SVG-based visualization component
- **Chat Panel**: Interactive AI assistant interface
- **Type-safe API**: Axios-based API client with TypeScript types

## MCP Server

The backend exposes an in-process MCP JSON-RPC endpoint for external agents:

- Endpoint: `POST /mcp`
- Methods: `initialize`, `tools/list`, `tools/call`, `prompts/list`, `prompts/get`
- Tools: auto-discovered from Spring AI `@Tool` methods (same as the in-app AI assistant)

Example (count EMs):

```json
{"jsonrpc":"2.0","id":1,"method":"tools/call","params":{"name":"countEMs","arguments":{}}}
```

Details: `docs/backend/MCP.md`

## Design Docs

Detailed design documentation is available in:

- Backend index: `docs/backend/README.md`
  - AI integration: `docs/backend/AI_INTEGRATION.md`
  - Architecture: `docs/backend/ARCHITECTURE.md`
  - Data model: `docs/backend/DATA_MODEL.md`
  - API: `docs/backend/API.md`
  - Configuration: `docs/backend/CONFIGURATION.md`
- Frontend index: `docs/frontend/README.md`
  - Architecture: `docs/frontend/ARCHITECTURE.md`
  - Components: `docs/frontend/COMPONENTS.md`
  - State and data flow: `docs/frontend/STATE_AND_DATA_FLOW.md`
  - Styling: `docs/frontend/STYLING.md`
  - API client: `docs/frontend/API_CLIENT.md`

## Data Model Rules

1. **E (Entity)**: Top-level objects being tracked
2. **SM (State Machine)**: Non-overlapping, contiguous time intervals for each entity
   - Multiple SMs per E, but not at the same time
   - Intervals are non-overlapping and contiguous
3. **CM (Concurrent Mode)**: Optional intervals fully contained within SMs
   - Must satisfy: `CM.startTime >= SM.startTime && CM.endTime <= SM.endTime`
   - At most one CM active at any instant per SM
4. **Timestamps**: All use `java.time.Instant` (ISO-8601 format)
5. **Intervals**: `[startTime, endTime)` - inclusive start, exclusive end

## Setup

### Prerequisites

- Java 17+
- Maven 3.8+
- Node.js 18+
- npm or yarn

### Backend Setup

1. Clone the repository
2. Set up environment variables for LLM API:

```bash
# For OpenRouter
export OPENAI_API_KEY=your-openrouter-api-key
export OPENAI_BASE_URL=https://openrouter.ai/api/v1
export OPENAI_MODEL=qwen/qvq-72b-preview

$env:OPENAI_API_KEY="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"; $env:OPENAI_BASE_URL="https://openrouter.ai/api/v1"; $env:OPENAI_MODEL="mistralai/devstral-2512:free"; mvn spring-boot:run


# For company LLM (OpenAI-compatible endpoint)
export OPENAI_API_KEY=your-company-api-key
export OPENAI_BASE_URL=https://your-company-llm-endpoint.com/v1
export OPENAI_MODEL=your-model-name

$env:OPENAI_API_KEY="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"; $env:OPENAI_BASE_URL="https://openrouter.ai/api"; $env:OPENAI_MODEL="mistralai/devstral-2512:free"; mvn spring-boot:run

```

```bash
# For OpenRouter
$env:OPENAI_API_KEY="XXX"
$env:OPENAI_BASE_URL="https://openrouter.ai/api/v1"
$env:OPENAI_MODEL="mistralai/devstral-2512:free"
mvn spring-boot:run

# For Timeline
$env:OPENAI_API_KEY="XXX"
$env:OPENAI_BASE_URL="https://openrouter.ai/api"
$env:OPENAI_MODEL="mistralai/devstral-2512:free"
mvn spring-boot:run
```


Or create a `.env` file in the root directory (add to `.gitignore`):

```properties
OPENAI_API_KEY=your-api-key
OPENAI_BASE_URL=https://openrouter.ai/api/v1
OPENAI_MODEL=qwen/qvq-72b-preview
```

3. Build and run the Spring Boot application:

```bash
mvn clean install
mvn spring-boot:run
```

The backend will start on `http://localhost:8080`

### Frontend Setup

1. Navigate to the frontend directory:

```bash
cd frontend
```

2. Install dependencies:

```bash
npm install
```

3. Start the development server:

```bash
npm run dev
```

The frontend will start on `http://localhost:3000`

## Usage

### Viewing the Timeline

1. Open your browser to `http://localhost:3000`
2. The timeline graph will display all entities with their state machines and concurrent modes
3. Different colors represent different types:
   - Red: State Machines (SM)
   - Purple: Concurrent Modes (CM)

### Using the AI Assistant

The AI assistant uses **24 tools** for comprehensive timeline operations:

**Query Examples:**
- "Show me all entities"
- "What state machines does E1 have?"
- "How many concurrent modes are there?"
- "What was active for E1 at 10:30?"
- "Get entity E3"

**Create Examples:**
- "Create a new entity called E9"
- "Add a state machine to E1 from 10:00 to 10:30"
- "Create a CM for SM5 from 11:05 to 11:25"

**Update Examples:**
- "Rename entity E1 to MainProduction"
- "Update SM 3's end time to 15:30"

**Delete Examples:**
- "Delete entity 8"
- "Remove state machine 15"

**Follow-up Questions (session history):**
```
User: "Show me E1"
AI: "E1 (ID: 1) runs from 2026-01-02T10:00:00Z..."

User: "What SMs does it have?"  // "it" refers to E1 from context
AI: "E1 has 3 state machines..."
```

Click **Clear** in the chat panel to reset conversation history.

## API Endpoints

### Timeline Endpoints

- `GET /api/timeline/entities` - Get all entities with their SMs and CMs
- `GET /api/timeline/entities/{id}` - Get entity by ID
- `POST /api/timeline/entities` - Create new entity
- `GET /api/timeline/state-machines/{id}` - Get SM by ID
- `POST /api/timeline/state-machines` - Create new SM
- `GET /api/timeline/concurrent-modes/{id}` - Get CM by ID
- `POST /api/timeline/concurrent-modes` - Create new CM

### AI Endpoints

- `POST /api/ai/chat` - Send message to AI assistant (with session support)
- `DELETE /api/ai/chat/session/{sessionId}` - Clear chat session history

**New Conversation:**
```json
// Request
{
  "message": "Show me all entities"
}

// Response
{
  "response": "Here are all the entities...",
  "sessionId": "abc-123-def"
}
```

**Continue Conversation:**
```json
// Request (include sessionId for context)
{
  "message": "What SMs does it have?",
  "sessionId": "abc-123-def"
}

// Response
{
  "response": "E1 has 3 state machines...",
  "sessionId": "abc-123-def"
}
```

**Session Features:**
- Max 20 messages per session
- 30-minute TTL with automatic cleanup
- Sessions enable context-aware follow-up questions

## Test Data

The application initializes with 8 entities, each with multiple state machines and concurrent modes:

- **Time Scale**: Minutes and seconds (not days)
- **Duration**: 15-45 minutes per entity
- **Format**: ISO-8601 timestamps (e.g., `2026-01-02T10:00:00Z`)

Example structure:
```
E1 [10:00 - 10:45]
├── SM1 [10:00 - 10:15]
│   └── CM1 [10:02 - 10:12]
├── SM2 [10:15 - 10:30]
│   └── CM2 [10:18 - 10:28]
└── SM3 [10:30 - 10:45]
    └── CM3 [10:32 - 10:42]
```

Note: CMs may extend beyond SM boundaries (30% probability in test data).

## Configuration

### application.properties

```properties
# Database (H2 in-memory)
spring.datasource.url=jdbc:h2:mem:timelinedb
spring.h2.console.enabled=true

# OpenRouter/OpenAI API Configuration
spring.ai.openai.api-key=${OPENAI_API_KEY}
spring.ai.openai.base-url=${OPENAI_BASE_URL:https://openrouter.ai/api/v1}
spring.ai.openai.chat.options.model=${OPENAI_MODEL:qwen/qvq-72b-preview}
spring.ai.openai.chat.options.temperature=0.7
```

## Technology Stack

### Backend
- Spring Boot 3.5.9
- Spring AI 1.1.2 (stable)
- Spring Data JPA
- H2 Database
- Lombok
- Java 21

### Frontend
- React 18
- TypeScript 5
- Vite 5
- Axios
- SVG for visualization

## Development

### Building for Production

Backend:
```bash
mvn clean package
java -jar target/timeline-0.0.1-SNAPSHOT.jar
```

Frontend:
```bash
cd frontend
npm run build
```

The built files will be in `frontend/dist/`

## License

This project is for demonstration and educational purposes.
