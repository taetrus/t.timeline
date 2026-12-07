# Timeline Viewer with AI Integration

An AI-powered timeline graph UI for tracking hierarchical state machines and concurrent modes, with optional live data generation.

## Features

- **Hierarchical EM/SM/CM tracking**: Model entities (EM), state machines (SM), and concurrent modes (CM)
- **Timeline visualization**: Interactive SVG graph with configurable rendering
- **Live timeline feed**: Server-Sent Events (SSE) stream with start/stop/reset + speed control
- **AI assistant**: Natural language queries and mutations via Spring AI tool calling
- **Speech-to-text**: Voice input with language selection (Turkish/English) via Whisper
- **Model selection**: Dynamic model switching with Free/Tool-Capable filters
- **Session history**: Multi-turn chat with server-side history
- **MCP server**: In-process MCP endpoint at `POST /mcp` exposing the same tools

## Architecture

### Backend (Spring Boot)

- **Domain models**: EM, SM, CM, S entities with JPA persistence
- **Repositories**: Spring Data JPA repositories for time-bound queries
- **Services**:
  - `TimelineService` for CRUD + validation
  - `LiveTimelineGenerator` for live EM/SM/CM generation and SSE broadcasting
- **AI integration**:
  - `TimelineTools` and `TimelineConfigTools` for tool callbacks
  - `TimelineAIService` for tool calling and session history
- **REST APIs**: Timeline CRUD, AI chat, live feed, and MCP

### Frontend (React + TypeScript)

- **Railway-timetable UI**: each EM is a service; see [DESIGN.md](DESIGN.md) for the visual system
- **ConfigurableTimeline**: service graph with a now-line, time windows (1m–All), phases (running, scheduled, completed) and AI-configurable overlays
- **TimetableLedger**: Stop / Arr / Dep / Dur table for the selected EM
- **LiveControlPanel**: Start/stop/reset/speed controls in the top bar
- **useLiveFeed**: SSE subscription hook with reconnection
- **ChatPanel**: Collapsible AI assistant with voice input; `/` focuses it; EM/SM/CM names in replies select the item
- **ModelSelector**: Dynamic model switching with filter checkboxes
- **MicrophoneButton**: Toggle recording with visual states
- **SpeechSettings**: Language selection (TR/EN) and auto-send option
- **Type-safe API**: Axios client with EM/SM/CM + live + speech endpoints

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

1. **EM (Entity)**: Top-level tracked object (names like EM1, EM2)
2. **SM (State Machine)**: Non-overlapping intervals per EM; contiguous segments are allowed
3. **CM (Concurrent Mode)**: Non-overlapping within an SM; must start at or after the SM start time; may extend beyond the SM end time
4. **Timestamps**: All use `java.time.Instant` (ISO-8601 format, UTC)
5. **Intervals**: `[startTime, endTime)` - inclusive start, exclusive end

## Setup

### Prerequisites

- Java 17+
- Maven 3.8+
- Node.js 18+
- npm or yarn

### Backend Setup

1. Configure AI access (optional for chat; UI works without it).

**OpenRouter (default profile):**

PowerShell: `$env:OPENAI_API_KEY="your-api-key"; $env:OPENAI_BASE_URL="https://openrouter.ai/api"; $env:OPENAI_MODEL="openrouter/free"; mvn spring-boot:run`

Bash: `OPENAI_API_KEY="your-api-key" OPENAI_BASE_URL="https://openrouter.ai/api" OPENAI_MODEL="openrouter/free" mvn spring-boot:run`

**LMStudio (local profile):**

PowerShell: `$env:SPRING_PROFILES_ACTIVE="lmstudio"; $env:LMSTUDIO_MODEL="liquid/lfm2.5-1.2b"; mvn spring-boot:run`

Bash: `SPRING_PROFILES_ACTIVE=lmstudio LMSTUDIO_MODEL="liquid/lfm2.5-1.2b" mvn spring-boot:run`

2. (Optional) Enable sample data.

PowerShell: `$env:APP_DATA_INIT_SAMPLE_DATA="true"; mvn spring-boot:run`

Bash: `APP_DATA_INIT_SAMPLE_DATA=true mvn spring-boot:run`

Or add `app.data.init-sample-data: true` to `src/main/resources/application.yml`.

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

### Run in GitHub Codespaces

The repository has a dev container (`.devcontainer/`). A codespace runs the backend and the frontend in the cloud. No local install is necessary.

1. Optional: add your OpenRouter key as a Codespaces secret named `OPENAI_API_KEY` (GitHub: Settings > Codespaces > Secrets). The AI chat needs it. The timeline and the live feed work without it.
2. On the repository page, click **Code > Codespaces > Create codespace on master**.
3. Wait for the first build. It downloads the Maven and npm dependencies (several minutes the first time).
4. Open the forwarded port **3000** ("Timeline Viewer") in the **Ports** tab.

When you open the codespace in the browser or in VS Code, it starts the backend and the frontend in two terminals ("backend" and "frontend"), where you can read their logs. A plain `gh codespace ssh` session does not start them; run `./mvnw spring-boot:run` and `npm --prefix frontend run dev` yourself. The forwarded port is private to your GitHub account unless you change its visibility. The codespace stops when idle, and the in-memory H2 data resets with each restart. Speech-to-text does not work there, because no Whisper server runs in the codespace.

### Speech-to-Text Setup (Optional)

Voice input requires a Whisper server. Choose one option:

**Option A: Docker (Recommended)**

PowerShell: `.\start-whisper.ps1`
Bash: `./start-whisper.sh`

Or manually:
```bash
docker run -d --name speaches -p 8000:8000 -v hf-hub-cache:/home/ubuntu/.cache/huggingface/hub ghcr.io/speaches-ai/speaches:latest-cpu && sleep 5 && curl -X POST http://localhost:8000/v1/models/Systran/faster-whisper-small --max-time 600
```

**Option B: Python (No Docker)**

```bash
pip install faster-whisper fastapi uvicorn python-multipart && python whisper_server.py
```

The speech service is configured in `application.yml` (all values can be overridden via environment variables):

```yaml
app:
  speech:
    enabled: ${WHISPER_ENABLED:true}
    whisper-url: ${WHISPER_URL:http://localhost:8000}
    model: ${WHISPER_MODEL:Systran/faster-whisper-small}
```

Example with custom Whisper URL:
- PowerShell: `$env:WHISPER_URL="http://my-whisper-server:8000"; mvn spring-boot:run`
- Bash: `WHISPER_URL="http://my-whisper-server:8000" mvn spring-boot:run`

## Usage

### Viewing the Timeline

1. Open your browser to `http://localhost:3000`
2. If sample data is enabled or the live feed is running, the timeline graph will render EM/SM/CM bars.
3. Use the Live Feed panel to start/stop/reset and adjust speed.

### Live Feed

- **Start**: begins generating EMs/SMs/CMs with compressed time
- **Stop**: halts generation and finalizes the current EM bounds
- **Reset**: deletes live-generated EMs and clears counters

### Using the AI Assistant

**Query Examples:**
- "Show me all EMs"
- "What state machines does EM1 have?"
- "How many concurrent modes are there?"
- "What was active for EM1 at 10:30?"

**Create Examples:**
- "Create a new entity called EM9"
- "Add a state machine to EM1 from 10:00 to 10:30"
- "Create a CM for SM5 from 11:05 to 11:25"

**Update Examples:**
- "Rename entity EM1 to MainProduction"
- "Update SM 3's end time to 15:30"

**Delete Examples:**
- "Delete entity 8"
- "Remove state machine 15"

Click **Clear** in the chat panel to reset conversation history.

### Voice Input

1. Click the microphone button (🎤) next to Send
2. Speak your message
3. Click again to stop recording
4. Text appears in input field (or auto-sends if enabled)

**Voice Settings (gear icon):**
- **Language**: Turkish (TR) or English (EN) - affects transcription accuracy
- **Auto-send**: When enabled, transcribed text sends immediately

### Model Selection

The model dropdown shows available AI models from your provider (OpenRouter or LMStudio).

**Filter checkboxes (OpenRouter only):**
- **Free**: Show only free models (default: unchecked)
- **Tool Capable**: Show only models that support function calling (default: checked)

The model count updates as you toggle filters. Settings persist across sessions.

## API Endpoints

### Timeline Endpoints

- `GET /api/timeline/ems` - Get all EMs with their SMs and CMs
- `GET /api/timeline/ems/{id}` - Get EM by ID
- `POST /api/timeline/ems` - Create a new EM
- `GET /api/timeline/sms/{id}` - Get SM by ID
- `POST /api/timeline/sms` - Create a new SM
- `GET /api/timeline/cms/{id}` - Get CM by ID
- `POST /api/timeline/cms` - Create a new CM

### Live Feed Endpoints

- `GET /api/timeline/live/stream` - SSE stream of live events
- `POST /api/timeline/live/start` - Start live generation
- `POST /api/timeline/live/stop` - Stop live generation
- `POST /api/timeline/live/reset` - Reset and delete live-generated data
- `GET /api/timeline/live/status` - Current generator status
- `PUT /api/timeline/live/speed?multiplier=10` - Set speed multiplier (1-100)

Live events are streamed as JSON payloads:

```json
{"type":"SM_CREATED","data":{"id":12,"emId":3,"name":"SM12","startTime":"2026-01-02T10:00:00Z","endTime":"2026-01-02T10:07:00Z","cms":[]}}
```

### AI Endpoints

- `POST /api/ai/chat` - Send message to AI assistant (with session support)
- `DELETE /api/ai/chat/session/{sessionId}` - Clear chat session history

### Speech-to-Text Endpoints

- `POST /api/speech/transcribe` - Transcribe audio file (multipart/form-data)
- `GET /api/speech/health` - Check Whisper service availability

### Model Endpoints

- `GET /api/models` - Get current model status and available models
- `POST /api/models/select` - Select a different model
- `POST /api/models/refresh` - Refresh the available models cache

## Test Data

Sample data is disabled by default. Enable it via `app.data.init-sample-data` or start the live feed to generate data on the fly.

Seeded dataset details:

- 8 EMs (EM1-EM8)
- 3-4 SMs per EM
- 2-3 CMs per EM
- Duration per EM: 15-45 minutes
- SM duration: 5-12 minutes
- CM duration: 60-80% of parent SM (may extend beyond SM)

Example structure:

```
EM1 [10:00 - 10:45]
  SM1 [10:00 - 10:12]
    CM1 [10:02 - 10:08]
  SM2 [10:12 - 10:27]
    CM2 [10:15 - 10:25]
```

Live generation uses compressed time with a configurable speed multiplier (default 10x).

## Configuration

- `src/main/resources/application.yml` contains shared defaults.
- `src/main/resources/application-openrouter.yml` configures OpenRouter usage.
- `src/main/resources/application-lmstudio.yml` configures local LMStudio usage.
- Set `SPRING_PROFILES_ACTIVE` to switch profiles.
- Set `APP_DATA_INIT_SAMPLE_DATA=true` to enable seeded data.

## Technology Stack

### Backend
- Spring Boot 3.5.9
- Spring AI 1.1.2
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
