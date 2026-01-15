# Deployment Summary

## Project Status: Complete and Working

The Timeline Viewer UI, live feed, and AI integration are implemented and functional.

## What Was Delivered

### Backend (Spring Boot + Java)

- **Domain Models**:
  - `EM.java` - Top-level entities
  - `SM.java` - State machines with time intervals
  - `CM.java` - Concurrent modes (nested within SMs)
  - `S.java` - Sensor data model

- **Data Layer**:
  - JPA repositories with custom time-range queries
  - H2 in-memory database
  - Automatic schema generation

- **Business Logic**:
  - `TimelineService` for CRUD + validation
  - Overlap detection for SMs
  - CM start-time validation (may extend beyond SM)
  - Active interval queries

- **Live Feed**:
  - `LiveTimelineGenerator` produces EM/SM/CM events
  - SSE stream at `/api/timeline/live/stream`
  - Start/stop/reset/speed controls

- **REST API**:
  - `/api/timeline/ems` for EM/SM/CM data
  - `/api/timeline/sms/{id}` and `/api/timeline/cms/{id}` for direct lookup
  - `/api/ai/chat` for AI assistant

- **AI Integration**:
  - Spring AI 1.1.2 tool calling
  - OpenRouter and LMStudio profiles
  - `TimelineTools` + `TimelineConfigTools` for data and UI config
  - In-process MCP server at `POST /mcp`

- **Sample Data**:
  - Optional seed data via `app.data.init-sample-data`
  - 8 EMs with 3-4 SMs and 2-3 CMs each

### Frontend (React + TypeScript)

- **Timeline Visualization**:
  - `ConfigurableTimeline` SVG renderer
  - Tick marks, tooltips, markers, and filters

- **Live Feed Controls**:
  - Start/stop/reset/speed panel
  - SSE updates applied incrementally

- **Chat Panel**:
  - Message history
  - Example prompts
  - Clear session support

- **Infrastructure**:
  - Vite for development and build
  - Axios for API calls
  - TypeScript for type safety

### Documentation

- `README.md` and `QUICKSTART.md` for setup and usage
- `PROJECT_STRUCTURE.md` for architecture overview
- `docs/backend` and `docs/frontend` for detailed design references

## How to Run

### 1. Start Backend

```bash
run-backend.bat
```

or:

```bash
mvn spring-boot:run
```

Backend starts on: **http://localhost:8080**

### 2. Start Frontend

```bash
run-frontend.bat
```

or:

```bash
cd frontend
npm install  # First time only
npm run dev
```

Frontend starts on: **http://localhost:3000**

### 3. Configure AI (Optional)

OpenRouter:

```bash
set OPENAI_API_KEY=your-openrouter-api-key
set OPENAI_BASE_URL=https://openrouter.ai/api
set OPENAI_MODEL=xiaomi/mimo-v2-flash:free
```

LMStudio:

```bash
set SPRING_PROFILES_ACTIVE=lmstudio
set LMSTUDIO_MODEL=liquid/lfm2.5-1.2b
```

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
- Native SVG
