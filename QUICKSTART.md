# Quick Start Guide

This guide will help you get the Timeline Viewer up and running quickly, including the AI chat and speech-to-text features.

## Prerequisites

Before starting, ensure you have:

- [ ] **Java 21+** (`java -version`)
- [ ] **Maven 3.8+** (`mvn -version`)
- [ ] **Node.js 18+** (`node -version`)
- [ ] **npm** (`npm -version`)
- [ ] **Docker** (optional, for Whisper server) (`docker --version`)
- [ ] **Python 3.10+** (optional, alternative to Docker for Whisper) (`python --version`)
- [ ] **OpenRouter API key** or company LLM endpoint (optional for AI chat)

---

## Quick Start (Minimum Setup)

### 1. Start the Backend

**PowerShell (Windows):**
```powershell
$env:OPENAI_API_KEY="your-openrouter-api-key"; $env:OPENAI_BASE_URL="https://openrouter.ai/api"; $env:OPENAI_MODEL="xiaomi/mimo-v2-flash:free"; mvn spring-boot:run
```

**Bash/Zsh (macOS/Linux):**
```bash
OPENAI_API_KEY="your-openrouter-api-key" OPENAI_BASE_URL="https://openrouter.ai/api" OPENAI_MODEL="xiaomi/mimo-v2-flash:free" mvn spring-boot:run
```

Wait for: `Started TimelineApplication in X seconds`

### 2. Start the Frontend

Open a **new terminal**:

```bash
cd frontend && npm install && npm run dev
```

### 3. Open the Application

Navigate to: **http://localhost:3000**

You should see the timeline graph and AI chat panel.

---

## Full Setup (With Speech-to-Text)

### Step 1: Environment Configuration

**PowerShell (Windows):**
```powershell
$env:OPENAI_API_KEY="sk-or-v1-your-key-here"; $env:OPENAI_BASE_URL="https://openrouter.ai/api"; $env:OPENAI_MODEL="xiaomi/mimo-v2-flash:free"
```

**Bash/Zsh (macOS/Linux):**
```bash
export OPENAI_API_KEY="sk-or-v1-your-key-here" OPENAI_BASE_URL="https://openrouter.ai/api" OPENAI_MODEL="xiaomi/mimo-v2-flash:free"
```

**Optional: Enable sample data**
```bash
# PowerShell: $env:APP_DATA_INIT_SAMPLE_DATA="true"
# Bash: export APP_DATA_INIT_SAMPLE_DATA=true
```

**Alternative: LMStudio (Local LLM)**
```bash
# PowerShell: $env:SPRING_PROFILES_ACTIVE="lmstudio"
# Bash: export SPRING_PROFILES_ACTIVE=lmstudio
```

### Step 2: Start the Whisper Server (Speech-to-Text)

Choose **one** of these options:

#### Option A: Docker (Recommended)

**PowerShell:** `.\start-whisper.ps1`
**Bash:** `./start-whisper.sh`

Or manually (works on both platforms):
```bash
docker run -d --name speaches -p 8000:8000 -v hf-hub-cache:/home/ubuntu/.cache/huggingface/hub ghcr.io/speaches-ai/speaches:latest-cpu && sleep 5 && curl -X POST http://localhost:8000/v1/models/Systran/faster-whisper-small --max-time 600
```

Verify model is loaded:
```bash
curl http://localhost:8000/v1/models
```

**For GPU acceleration (NVIDIA):**
```bash
docker run -d --name speaches --gpus=all -p 8000:8000 -v hf-hub-cache:/home/ubuntu/.cache/huggingface/hub ghcr.io/speaches-ai/speaches:latest-cuda
```

#### Option B: Python (No Docker)

```bash
pip install faster-whisper fastapi uvicorn python-multipart && python whisper_server.py
```

For GPU support:
```bash
# PowerShell: $env:WHISPER_DEVICE="cuda"; python whisper_server.py
# Bash: WHISPER_DEVICE=cuda python whisper_server.py
```

The Python server auto-downloads the model on first transcription request.

### Step 3: Start the Backend

```bash
mvn spring-boot:run
```

### Step 4: Start the Frontend

```bash
cd frontend && npm install && npm run dev
```

### Step 5: Verify Everything Works

| Service | URL | Expected |
|---------|-----|----------|
| Frontend | http://localhost:3000 | Timeline UI with chat |
| Backend | http://localhost:8080/api/timeline/ems | JSON with EMs |
| Whisper | http://localhost:8000/health | `{"status": "ok"}` |
| Speech API | http://localhost:8080/api/speech/health | `{"available": true}` |

---

## Speech-to-Text Usage

1. Click the **microphone button** (🎤) next to the Send button
2. Speak your message
3. Click the microphone again to stop recording
4. The transcribed text appears in the input field (or auto-sends if enabled)

### Voice Settings (Gear Icon)

- **Language**: Select Turkish (TR) or English (EN) - affects transcription accuracy
- **Auto-send**: When enabled, transcribed text is sent immediately without review

---

## Configuration Reference

### application.yml Settings

```yaml
# AI Chat Configuration
spring:
  ai:
    openai:
      api-key: ${OPENAI_API_KEY:your-key}
      base-url: ${OPENAI_BASE_URL:https://openrouter.ai/api}
      chat:
        options:
          model: ${OPENAI_MODEL:xiaomi/mimo-v2-flash:free}
          temperature: 0.2
          max-tokens: 5000

# Speech-to-Text Configuration (all configurable via env vars)
app:
  speech:
    enabled: ${WHISPER_ENABLED:true}
    whisper-url: ${WHISPER_URL:http://localhost:8000}
    model: ${WHISPER_MODEL:Systran/faster-whisper-small}
```

**Environment Variables for Speech:**
| Variable | Default | Description |
|----------|---------|-------------|
| `WHISPER_URL` | `http://localhost:8000` | Whisper server address |
| `WHISPER_MODEL` | `Systran/faster-whisper-small` | Model to use |
| `WHISPER_ENABLED` | `true` | Enable/disable speech |

### Available Whisper Models

| Model | Size | Languages | Speed |
|-------|------|-----------|-------|
| `Systran/faster-whisper-tiny` | ~75MB | Multi | Fastest |
| `Systran/faster-whisper-base` | ~150MB | Multi | Fast |
| `Systran/faster-whisper-small` | ~244MB | Multi | Medium |
| `Systran/faster-whisper-medium` | ~769MB | Multi | Slower |
| `Systran/faster-whisper-large-v3` | ~1.5GB | Multi | Best quality |

For Turkish + English, use `small` or larger for best accuracy.

---

## Docker Commands Reference

### Whisper Server (Speaches)

```bash
# Start
docker run -d --name speaches -p 8000:8000 -v hf-hub-cache:/home/ubuntu/.cache/huggingface/hub ghcr.io/speaches-ai/speaches:latest-cpu

# Stop / Remove / Logs
docker stop speaches && docker rm speaches
docker logs -f speaches

# Download a model
curl -X POST http://localhost:8000/v1/models/Systran/faster-whisper-small --max-time 600

# List installed models
curl http://localhost:8000/v1/models
```

### GPU Support (NVIDIA)

```bash
docker run --rm --gpus all nvidia/cuda:11.0-base nvidia-smi  # Check GPU
docker run -d --name speaches --gpus=all -p 8000:8000 -v hf-hub-cache:/home/ubuntu/.cache/huggingface/hub ghcr.io/speaches-ai/speaches:latest-cuda
```

---

## Troubleshooting

### Whisper Server Issues

**Error: "Model not installed"**
```bash
curl -X POST http://localhost:8000/v1/models/Systran/faster-whisper-small --max-time 600
```

**Error: "Cannot connect to Whisper service"**
```bash
docker ps                    # Check if container is running
docker logs speaches         # Check container logs
curl http://localhost:8000/health  # Verify endpoint
```

**Transcription fails silently**
- Check backend logs for errors
- Verify the model name in `application.yml` matches an installed model

### Backend Issues

**Error: "OPENAI_API_KEY is not set"**
- Set the environment variable before starting
- Or update `application.yml` directly

**Error: Port 8080 in use**

PowerShell: `netstat -ano | findstr :8080` then `taskkill /PID <PID> /F`
Bash/macOS: `lsof -i :8080` then `kill -9 <PID>`

### Frontend Issues

**Blank page**
- Check browser console (F12) for errors
- Ensure backend is running on port 8080

**Speech settings popup hidden**
- This was fixed - ensure you have the latest code
- The popup uses `position: fixed` to appear above other elements

### AI Chat Issues

**"Failed to process request"**
- Verify API key is valid
- Check the model supports function calling
- Review backend logs for detailed errors

---

## API Endpoints

### Timeline
| Method | Endpoint | Description |
|--------|----------|-------------|
| GET | `/api/timeline/ems` | Get all EMs |
| GET | `/api/timeline/ems/{id}` | Get EM by ID |
| POST | `/api/timeline/ems` | Create EM |
| POST | `/api/timeline/sms` | Create SM |
| POST | `/api/timeline/cms` | Create CM |

### AI Chat
| Method | Endpoint | Description |
|--------|----------|-------------|
| POST | `/api/ai/chat` | Send message to AI |
| DELETE | `/api/ai/chat/session/{id}` | Clear session |

### Speech-to-Text
| Method | Endpoint | Description |
|--------|----------|-------------|
| POST | `/api/speech/transcribe` | Transcribe audio |
| GET | `/api/speech/health` | Check Whisper status |

### Live Feed
| Method | Endpoint | Description |
|--------|----------|-------------|
| GET | `/api/timeline/live/stream` | SSE event stream |
| POST | `/api/timeline/live/start` | Start generation |
| POST | `/api/timeline/live/stop` | Stop generation |
| POST | `/api/timeline/live/reset` | Reset live data |

---

## Development Tips

### Hot Reload
- **Backend**: Changes auto-restart with Spring DevTools
- **Frontend**: Vite provides instant HMR

### Database Console
Access H2 at: http://localhost:8080/h2-console
- JDBC URL: `jdbc:h2:mem:timelinedb`
- Username: `sa`
- Password: (empty)

### Debug Logging

Add to `application.yml`:
```yaml
logging:
  level:
    com.kk.timeline: DEBUG
    org.springframework.ai: DEBUG
```

---

## File Structure

```
t.timeline/
├── src/main/java/          # Backend Java code
├── frontend/               # React frontend
├── whisper_server.py       # Python Whisper server (alternative)
├── start-whisper.ps1       # PowerShell script to start Docker Whisper
├── start-whisper.sh        # Bash script to start Docker Whisper (macOS/Linux)
├── application.yml         # Main configuration
├── QUICKSTART.md           # This file
└── CLAUDE.md               # AI assistant guide
```

---

## Support

- Check `README.md` for detailed documentation
- Review `CLAUDE.md` for codebase architecture
- Spring AI docs: https://docs.spring.io/spring-ai/reference/
- Speaches docs: https://speaches.ai/

Happy coding! 🎉
