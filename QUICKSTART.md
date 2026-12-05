# Timeline Viewer -- Quick Start Guide

Get the Timeline Viewer running from zero to a working system. This guide covers every
startup path: standalone, with AI, with speech, and with MCP clients.

**Last Updated**: 2026-02-07

---

## Table of Contents

1. [Prerequisites](#1-prerequisites)
2. [Quick Start (3 Minutes)](#2-quick-start-3-minutes)
3. [Enabling Sample Data](#3-enabling-sample-data)
4. [Using the Live Feed](#4-using-the-live-feed)
5. [AI Chat Setup](#5-ai-chat-setup)
6. [Speech-to-Text Setup](#6-speech-to-text-setup-optional)
7. [MCP Server Setup](#7-mcp-server-setup)
8. [Verification Matrix](#8-verification-matrix)
9. [Configuration Reference](#9-configuration-reference)
10. [API Quick Reference](#10-api-quick-reference)
11. [Troubleshooting](#11-troubleshooting)
12. [Development Tips](#12-development-tips)
13. [Next Steps](#13-next-steps)

---

## 1. Prerequisites

### Required

| Tool | Minimum Version | Check Command |
|------|----------------|---------------|
| Java | 21+ | `java -version` |
| Maven | 3.8+ | `mvn -version` |
| Node.js | 18+ | `node -version` |
| npm | 9+ | `npm -version` |

### Optional (by Feature)

| Tool | Needed For | Check Command |
|------|-----------|---------------|
| Docker | Whisper speech server | `docker --version` |
| Python 3.10+ | Alternative Whisper (no Docker) | `python --version` |
| OpenRouter API key | AI chat (cloud) | Sign up at [openrouter.ai](https://openrouter.ai) |
| LMStudio | AI chat (local) | Download from [lmstudio.ai](https://lmstudio.ai) |

> **Note**: The timeline visualization and live feed work **without** AI credentials or Whisper.
> AI chat and speech are opt-in features.

---

## 2. Quick Start (3 Minutes)

### Step 1: Start the Backend

**Without AI** (timeline + live feed only):

```bash
mvn spring-boot:run
```

**With AI chat** (OpenRouter -- default provider):

Bash:
```bash
OPENAI_API_KEY="sk-or-v1-your-key" \
OPENAI_BASE_URL="https://openrouter.ai/api" \
OPENAI_MODEL="openrouter/free" \
mvn spring-boot:run
```

PowerShell:
```powershell
$env:OPENAI_API_KEY="sk-or-v1-your-key"
$env:OPENAI_BASE_URL="https://openrouter.ai/api"
$env:OPENAI_MODEL="openrouter/free"
mvn spring-boot:run
```

Wait for: `Started TimelineApplication in X seconds`

### Step 2: Start the Frontend

Open a **new terminal**:

```bash
cd frontend && npm install && npm run dev
```

Runs on port 3000 with hot module replacement.

### Step 3: Open the Application

Navigate to **http://localhost:3000**

You should see:
- Header with a real-time clock
- Empty timeline area (no data yet -- see [Section 3](#3-enabling-sample-data) or [Section 4](#4-using-the-live-feed))
- Live Control Panel (Start/Stop/Reset buttons, speed slider)
- Chat panel on the right (functional only with AI credentials)

### Step 4: Get Some Data

Choose one:
- **Sample data**: Add `APP_DATA_INIT_SAMPLE_DATA=true` env var and restart backend (see [Section 3](#3-enabling-sample-data))
- **Live feed**: Click the **Start** button in the Live Control Panel (see [Section 4](#4-using-the-live-feed))
- **AI chat**: Ask the AI to "Create a new EM called Test" (see [Section 5](#5-ai-chat-setup))

---

## 3. Enabling Sample Data

The `DataInitializer` component creates pre-built test data on startup.

### Enable It

Add the environment variable before starting the backend:

Bash:
```bash
APP_DATA_INIT_SAMPLE_DATA=true OPENAI_API_KEY="your-key" mvn spring-boot:run
```

PowerShell:
```powershell
$env:APP_DATA_INIT_SAMPLE_DATA="true"
mvn spring-boot:run
```

### What It Creates

| Entity | Count | Details |
|--------|-------|---------|
| EMs | 8 (EM1-EM8) | Each 15-45 minutes total duration |
| SMs per EM | 3-4 | 5-12 minutes each, non-overlapping, contiguous |
| CMs per SM | 1-2 | 60-80% of parent SM duration, ~30% extend beyond SM |

All times are in UTC with seconds precision. Data is in-memory (H2) and resets on backend restart.

### Verify

```bash
curl http://localhost:8080/api/timeline/ems | python -m json.tool
```

Should return 8 EMs with nested SMs and CMs.

---

## 4. Using the Live Feed

The live feed generates EMs, SMs, and CMs in **real-time** with configurable time compression.
Data streams to the frontend via Server-Sent Events (SSE).

### Controls

In the UI, use the **Live Control Panel** (above the timeline):

| Button | Action |
|--------|--------|
| **Start** | Begin generating new EMs/SMs/CMs in real time |
| **Stop** | Pause generation (existing data remains) |
| **Reset** | Stop generation AND delete all live-generated data |
| **Speed slider** | 1x-50x time compression (default: 10x) |

### What Happens

- A new EM spawns every ~8 simulated seconds
- Each EM gets 2-4 SMs (5-15 second durations)
- 70% of SMs get a CM; 30% of CMs extend beyond their parent SM
- Events appear on the timeline in real-time (EM_CREATED, SM_CREATED, CM_CREATED, etc.)
- In-progress items show with a green border until their end time is set

### Programmatic Control

```bash
# Start
curl -X POST http://localhost:8080/api/timeline/live/start

# Stop
curl -X POST http://localhost:8080/api/timeline/live/stop

# Reset
curl -X POST http://localhost:8080/api/timeline/live/reset

# Set speed (1-50x)
curl -X PUT "http://localhost:8080/api/timeline/live/speed?multiplier=20"

# Check status
curl http://localhost:8080/api/timeline/live/status
```

---

## 5. AI Chat Setup

The AI chat uses LLM function calling to query and modify timeline data. Two providers are supported.

### Option A: OpenRouter (Cloud) -- Default

1. Get an API key from [openrouter.ai](https://openrouter.ai)
2. Set environment variables:

Bash:
```bash
OPENAI_API_KEY="sk-or-v1-your-key" \
OPENAI_BASE_URL="https://openrouter.ai/api" \
OPENAI_MODEL="openrouter/free" \
mvn spring-boot:run
```

PowerShell:
```powershell
$env:OPENAI_API_KEY="sk-or-v1-your-key"
$env:OPENAI_BASE_URL="https://openrouter.ai/api"
$env:OPENAI_MODEL="openrouter/free"
mvn spring-boot:run
```

#### Recommended Models

| Model | Cost | Quality | Tool Calling |
|-------|------|---------|-------------|
| `openrouter/free` (default) | Free | Good (tested 2026-12-04); serving model varies per request | Yes |
| `nvidia/nemotron-3-ultra-550b-a55b:free` | Free | Good (tested 2026-12-04) | Yes |
| `nvidia/nemotron-3.5-super-vl:free` | Free | Good (tested 2026-12-04) | Yes |
| Paid OpenAI / Anthropic models | Paid | Not tested | Yes |

OpenRouter removes free models without notice. The default `openrouter/free` router picks an available free model, so it does not break when one model goes away. If you pin a model with `OPENAI_MODEL` and chat returns HTTP 404 "no provider serves this model anymore", pick another model with `isFree` and `supportsTools` from `GET /api/models`.

You can switch models at runtime using the **ModelSelector** dropdown in the chat panel.
Filter by "Free" and "Tool Capable" checkboxes to find compatible models.

### Option B: LMStudio (Local)

1. Download and install [LMStudio](https://lmstudio.ai)
2. Load a function-calling model (e.g., `liquid/lfm2.5-1.2b`)
3. Start the server in LMStudio on `localhost:1234`
4. Start the backend with the `lmstudio` profile:

Bash:
```bash
SPRING_PROFILES_ACTIVE=lmstudio mvn spring-boot:run
```

PowerShell:
```powershell
$env:SPRING_PROFILES_ACTIVE="lmstudio"
mvn spring-boot:run
```

### Example Chat Queries

Try these in the chat panel:

**Queries (name-based -- "EM1" refers to the name field, not the database ID):**
```
"Show me all EMs"
"What SMs does EM1 have?"
"Get CM7"
"How many SMs are there?"
"What was active at 10:15?"
```

**Mutations:**
```
"Create a new EM called Test"
"Add an SM to EM1 from 2026-01-02T15:00:00Z to 2026-01-02T15:30:00Z"
"Rename EM3 to Production"
"Delete EM8"
```

**Visualization (AI modifies the timeline display):**
```
"Zoom to 200%"
"Highlight EM1 and EM2"
"Filter to show only EM1"
"Change SM color to blue"
"Reset the view"
```

**Follow-up conversations (session context maintained):**
```
User: "Show me EM1"
User: "What SMs does it have?"    // "it" = EM1
User: "Tell me about the first one"  // context-aware
```

### Session Behavior

- Each conversation maintains up to **20 messages** of history
- Sessions expire after **30 minutes** of inactivity
- Click **Clear** in the chat header to reset the conversation
- Switching models clears the session automatically

---

## 6. Speech-to-Text Setup (Optional)

The speech feature uses a Whisper-compatible server for audio transcription.
Two deployment options are available.

### Option A: Docker (Recommended)

Use the provided scripts:

Bash: `./start-whisper.sh`
PowerShell: `.\start-whisper.ps1`

Or run manually:
```bash
docker run -d --name speaches \
  -p 8000:8000 \
  -v hf-hub-cache:/home/ubuntu/.cache/huggingface/hub \
  ghcr.io/speaches-ai/speaches:latest-cpu

# Wait for startup, then download the model
sleep 10
curl -X POST http://localhost:8000/v1/models/Systran/faster-whisper-small --max-time 600
```

**For NVIDIA GPU acceleration:**
```bash
docker run -d --name speaches --gpus=all \
  -p 8000:8000 \
  -v hf-hub-cache:/home/ubuntu/.cache/huggingface/hub \
  ghcr.io/speaches-ai/speaches:latest-cuda
```

### Option B: Python (No Docker)

```bash
pip install faster-whisper fastapi uvicorn python-multipart
python whisper_server.py
```

For GPU: `WHISPER_DEVICE=cuda python whisper_server.py`

The Python server auto-downloads the model on first transcription.

### Custom Whisper URL

If your Whisper server runs on a different host/port:

Bash: `WHISPER_URL="http://my-whisper:9000" mvn spring-boot:run`
PowerShell: `$env:WHISPER_URL="http://my-whisper:9000"; mvn spring-boot:run`

### Available Models

| Model | Download Size | Quality | Speed |
|-------|-------------|---------|-------|
| `Systran/faster-whisper-tiny` | ~75 MB | Basic | Fastest |
| `Systran/faster-whisper-base` | ~150 MB | Fair | Fast |
| `Systran/faster-whisper-small` | ~244 MB | Good (default) | Medium |
| `Systran/faster-whisper-medium` | ~769 MB | Great | Slower |
| `Systran/faster-whisper-large-v3` | ~1.5 GB | Best | Slowest |

For Turkish + English, use `small` or larger for best accuracy.

### Using Speech in the UI

1. Click the **microphone button** next to the Send button
2. Speak your message
3. Click the microphone again to stop recording
4. Transcribed text appears in the input field (or auto-sends if enabled)
5. Use the **gear icon** to configure:
   - **Language**: TR (Turkish) or EN (English)
   - **Auto-send**: Send transcription immediately vs. review first

---

## 7. MCP Server Setup

The backend automatically runs as an MCP (Model Context Protocol) server, exposing timeline
tools to external AI clients like Claude Desktop.

### Endpoints

| Endpoint | Method | Purpose |
|----------|--------|---------|
| `/sse` | GET | SSE connection (receive session ID) |
| `/mcp/message` | POST | JSON-RPC messages |

### What's Exposed

| Type | Count | Examples |
|------|-------|---------|
| Tools | 37 | getAllEMs, createSM, zoomTimeline, etc. |
| Resources | 12 | timeline://ems, timeline://em/name/EM1, etc. |
| Prompts | 8 | analyze-em, find-time-gaps, timeline-summary, etc. |

### Connecting a Client

Add to your MCP client configuration (e.g., `.mcp.json` or Claude Desktop config):

```json
{
  "mcpServers": {
    "timeline": {
      "url": "http://localhost:8080/sse"
    }
  }
}
```

### Testing with curl

```bash
# Establish SSE connection (will output session info)
curl -N http://localhost:8080/sse

# In another terminal, send an initialize message
curl -X POST http://localhost:8080/mcp/message \
  -H "Content-Type: application/json" \
  -d '{"jsonrpc":"2.0","method":"initialize","id":1,"params":{"capabilities":{}}}'
```

---

## 8. Verification Matrix

After starting all services, verify each is working:

| Service | URL | Expected Result | Required For |
|---------|-----|-----------------|--------------|
| Frontend | http://localhost:3000 | Timeline UI | Always |
| Backend API | http://localhost:8080/api/timeline/ems | JSON array | Always |
| H2 Console | http://localhost:8080/h2-console | Database UI | Debug only |
| AI Chat | `POST /api/ai/chat {"message":"hi"}` | JSON response | AI features |
| Whisper | http://localhost:8000/health | `{"status":"ok"}` | Speech |
| Speech API | http://localhost:8080/api/speech/health | `{"available":true}` | Speech |
| MCP Server | http://localhost:8080/sse | SSE stream | MCP clients |
| Live Status | http://localhost:8080/api/timeline/live/status | JSON status | Live feed |
| Model List | http://localhost:8080/api/models | Model info | AI features |

### H2 Console Access

- URL: http://localhost:8080/h2-console
- JDBC URL: `jdbc:h2:mem:timelinedb`
- Username: `sa`
- Password: *(empty)*

---

## 9. Configuration Reference

### Environment Variables

| Variable | Default | Description |
|----------|---------|-------------|
| `OPENAI_API_KEY` | *(none -- required for AI)* | API key for OpenRouter or LLM provider |
| `OPENAI_BASE_URL` | `https://openrouter.ai/api` | LLM API base URL |
| `OPENAI_MODEL` | `openrouter/free` | Default AI model |
| `SPRING_PROFILES_ACTIVE` | `openrouter` | Spring profile (`openrouter` or `lmstudio`) |
| `APP_DATA_INIT_SAMPLE_DATA` | `false` | Load 8 sample EMs on startup |
| `WHISPER_URL` | `http://localhost:8000` | Whisper server address |
| `WHISPER_MODEL` | `Systran/faster-whisper-small` | Speech model name |
| `WHISPER_ENABLED` | `true` | Enable/disable speech feature |
| `LMSTUDIO_MODEL` | `liquid/lfm2.5-1.2b` | Default model for LMStudio profile |

### Configuration Files

| File | Purpose |
|------|---------|
| `src/main/resources/application.yml` | Shared config (database, Whisper, logging) |
| `src/main/resources/application-openrouter.yml` | OpenRouter settings (API key, headers, timeout 30s) |
| `src/main/resources/application-lmstudio.yml` | LMStudio settings (localhost:1234, no headers, timeout 60s) |

### Debug Logging

Add to `application.yml` or pass as env vars:

```yaml
logging:
  level:
    com.kk.timeline: DEBUG
    com.kk.timeline.ai: DEBUG
    com.kk.timeline.mcp: TRACE
    org.springframework.ai: DEBUG
```

---

## 10. API Quick Reference

### Timeline CRUD (`/api/timeline`)

| Method | Path | Body | Description |
|--------|------|------|-------------|
| GET | `/ems` | -- | All EMs (nested SMs, CMs) |
| GET | `/ems/{id}` | -- | Single EM |
| POST | `/ems` | `{ "name": "EM9" }` | Create EM |
| GET | `/sms/{id}` | -- | Single SM |
| POST | `/sms` | `{ "emId": 1, "name": "SM1", "startTime": "...", "endTime": "..." }` | Create SM |
| GET | `/cms/{id}` | -- | Single CM |
| POST | `/cms` | `{ "smId": 1, "name": "CM1", "startTime": "...", "endTime": "..." }` | Create CM |

### AI Chat (`/api/ai`)

| Method | Path | Body | Description |
|--------|------|------|-------------|
| POST | `/chat` | `{ "message": "...", "sessionId": "..." }` | Send chat message |
| DELETE | `/chat/session/{id}` | -- | Clear session history |

### Live Feed (`/api/timeline/live`)

| Method | Path | Description |
|--------|------|-------------|
| GET | `/stream` | SSE event stream |
| POST | `/start` | Start generation |
| POST | `/stop` | Stop generation |
| POST | `/reset` | Stop + delete live data |
| GET | `/status` | Current status |
| PUT | `/speed?multiplier=X` | Set speed (1-50) |

### Speech (`/api/speech`)

| Method | Path | Description |
|--------|------|-------------|
| POST | `/transcribe` | Multipart: `file` + `language` |
| GET | `/health` | Whisper availability |

### Models (`/api/models`)

| Method | Path | Description |
|--------|------|-------------|
| GET | `/` | Current model + available |
| GET | `/available` | Available models list |
| POST | `/select` | `{ "modelId": "..." }` |
| POST | `/refresh` | Refresh model cache |

### MCP (`/sse`, `/mcp/message`)

| Method | Path | Description |
|--------|------|-------------|
| GET | `/sse` | SSE connection |
| POST | `/mcp/message` | JSON-RPC (initialize, tools/list, tools/call, etc.) |

---

## 11. Troubleshooting

### Backend Won't Start

| Symptom | Cause | Fix |
|---------|-------|-----|
| Port 8080 in use | Another process | Bash: `lsof -i :8080` then `kill <PID>` / PowerShell: `netstat -ano \| findstr :8080` then `taskkill /PID <PID> /F` |
| `OPENAI_API_KEY is not set` | Missing env var | Set it or remove AI dependency |
| Build fails | Dependency issue | `mvn clean install -U` |

### AI Chat Issues

| Symptom | Cause | Fix |
|---------|-------|-----|
| HTTP 405 from OpenRouter | Missing headers | Verify `app.openrouter.enabled=true` in profile (default for `openrouter` profile) |
| "Request timed out" | Model too slow | Try a faster model; increase `app.ai.request-timeout` |
| Functions not called | Model doesn't support tools | Switch to a model with function calling support (see model table above) |
| 401/403 from OpenRouter | Invalid API key | Check `OPENAI_API_KEY` value |
| "Session lost" | Session expired | Sessions expire after 30 min inactivity; just keep chatting |

### Speech Issues

| Symptom | Cause | Fix |
|---------|-------|-----|
| "Cannot connect to Whisper" | Server not running | Start Whisper: `./start-whisper.sh` or `docker ps` to check |
| "Model not installed" | Model not downloaded | `curl -X POST http://localhost:8000/v1/models/Systran/faster-whisper-small --max-time 600` |
| Transcription fails | Wrong model name | Check `WHISPER_MODEL` matches an installed model |
| No microphone access | Browser permission | Allow microphone in browser settings |

### Frontend Issues

| Symptom | Cause | Fix |
|---------|-------|-----|
| Blank page | Backend not running | Start backend on port 8080 first |
| "Network Error" | Proxy misconfigured | Check `vite.config.ts` proxies `/api` to `localhost:8080` |
| Timeline empty | No data loaded | Enable sample data or start live feed |

### Live Feed Issues

| Symptom | Cause | Fix |
|---------|-------|-----|
| Events not appearing | SSE disconnected | Check browser console; refresh page to reconnect |
| Data not updating | Generation stopped | Click Start in Live Control Panel |

---

## 12. Development Tips

### Hot Reload

- **Backend**: Spring DevTools auto-restarts on class changes
- **Frontend**: Vite provides instant hot module replacement (HMR)

### Production Build

```bash
# Backend: package as JAR
mvn clean package -DskipTests
java -jar target/timeline-*.jar

# Frontend: build static assets
cd frontend && npm run build
# Output in frontend/dist/ -- serve with any static server
```

### Running Tests

```bash
# Backend
mvn test

# Frontend type check
cd frontend && npm run build
```

### Useful curl Commands

```bash
# Create an EM
curl -X POST http://localhost:8080/api/timeline/ems \
  -H "Content-Type: application/json" \
  -d '{"name": "TestEM"}'

# Chat with AI
curl -X POST http://localhost:8080/api/ai/chat \
  -H "Content-Type: application/json" \
  -d '{"message": "Show me all EMs"}'

# Continue conversation (use sessionId from previous response)
curl -X POST http://localhost:8080/api/ai/chat \
  -H "Content-Type: application/json" \
  -d '{"message": "What SMs does EM1 have?", "sessionId": "abc-123"}'
```

---

## 13. Next Steps

| Document | What It Covers |
|----------|---------------|
| [docs/ARCHITECTURE.md](./docs/ARCHITECTURE.md) | Architecture, domain model, PlantUML diagrams (21 diagrams) |
| [CLAUDE.md](./CLAUDE.md) | AI assistant reference, all 37 tools, conventions |
| [TROUBLESHOOTING.md](./TROUBLESHOOTING.md) | Extended problem solving |
| [docs/](./docs/) | Detailed subsystem docs (backend, frontend, MCP, live generation) |
| [docs/FOR[kerem].md](./docs/FOR%5Bkerem%5D.md) | Plain-language project explanation with lessons learned |

---

*Generated: 2026-02-07 | Timeline Viewer v1.0*
