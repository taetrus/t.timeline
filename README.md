# Timeline Viewer with AI Integration

An AI-powered timeline graph UI for tracking hierarchical state machines and concurrent modes with in-company LLM integration.

## Features

- **Hierarchical State Machine Tracking**: Track entities (E), state machines (SM), and concurrent modes (CM)
- **Timeline Visualization**: Interactive SVG-based timeline graph showing temporal relationships
- **AI Assistant**: Chat with an LLM to query and manipulate timeline data using natural language
- **Tool Calling**: LLM can invoke backend services through Spring AI function calling
- **OpenRouter Support**: Compatible with OpenRouter API for accessing various LLM models

## Architecture

### Backend (Spring Boot)

- **Domain Models**: E, SM, CM, S entities with JPA persistence
- **Repositories**: Spring Data JPA repositories for data access
- **Services**: `TimelineService` for business logic
- **AI Integration**:
  - `TimelineFunctions`: Single source of Spring AI tool definitions that invoke `TimelineService`
  - `TimelineAIService`: Implements tool calling loop with Spring AI
- **REST API**: Controllers for timeline data and AI chat

### Frontend (React + TypeScript)

- **Timeline Graph**: SVG-based visualization component
- **Chat Panel**: Interactive AI assistant interface
- **Type-safe API**: Axios-based API client with TypeScript types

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

The AI assistant provides context-aware responses about your timeline data. It has access to all entities, state machines, and concurrent modes in the system and can answer questions like:

- "Show me all entities"
- "What state machines are there for E1?"
- "List all concurrent modes"
- "When does SM2 start and end?"
- "What concurrent modes are in SM3?"

**Note**: The current implementation uses context-based prompting rather than function calling. The AI receives a snapshot of the current timeline data with each query and provides intelligent responses based on that context. For production use with function calling capabilities, you can extend the `TimelineAIService` to use Spring AI's function calling features when using compatible models.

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

- `POST /api/ai/chat` - Send message to AI assistant

Request body:
```json
{
  "message": "Show me all entities"
}
```

Response:
```json
{
  "response": "Here are all the entities..."
}
```

## Test Data

The application initializes with sample data:

### Entity E1
- **SM1**: 2024-01-01 to 2024-01-06 (5 days)
- **SM2**: 2024-01-06 to 2024-01-13 (7 days)
  - **CM1**: 2024-01-07 to 2024-01-12 (5 days within SM2)
- **SM3**: 2024-01-13 to 2024-01-19 (6 days)
  - **CM2**: 2024-01-14 to 2024-01-18 (4 days within SM3)

### Entity E2
- **SM4**: 2024-01-03 to 2024-01-09 (6 days)
  - **CM3**: 2024-01-04 to 2024-01-08 (4 days within SM4)
- **SM5**: 2024-01-09 to 2024-01-16 (7 days)
  - **CM4**: 2024-01-11 to 2024-01-15 (4 days within SM5)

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
