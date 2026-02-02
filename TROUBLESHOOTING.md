# Troubleshooting Guide

## AI Chat Issues

### 401/403 from OpenRouter or Company LLM

**Symptom**: AI chat returns authorization errors.

**Solution**:

1. Confirm environment variables are set:

   PowerShell: `$env:OPENAI_API_KEY="your-api-key"; $env:OPENAI_BASE_URL="https://openrouter.ai/api"; $env:OPENAI_MODEL="xiaomi/mimo-v2-flash:free"`

   Bash: `export OPENAI_API_KEY="your-api-key" OPENAI_BASE_URL="https://openrouter.ai/api" OPENAI_MODEL="xiaomi/mimo-v2-flash:free"`

2. Restart the backend after setting variables.

### 405 Errors with OpenRouter

**Symptom**: OpenRouter returns `HTTP 405` when chat is invoked.

**Solution**:

- Make sure the `openrouter` profile is active (default).
- Verify `app.openrouter.enabled=true` in `application-openrouter.yml`.
- Ensure you are using the `/api/ai/chat` endpoint and not the OpenRouter endpoint directly.

### Using LMStudio Instead

If you have a local LMStudio server running:

PowerShell: `$env:SPRING_PROFILES_ACTIVE="lmstudio"; $env:LMSTUDIO_MODEL="liquid/lfm2.5-1.2b"`

Bash: `export SPRING_PROFILES_ACTIVE=lmstudio LMSTUDIO_MODEL="liquid/lfm2.5-1.2b"`

Restart the backend.

## Timeline Data Issues

### Timeline shows no data

**Cause**: Sample data is disabled and no live feed is running.

**Fix**:

- Enable sample data:
  - PowerShell: `$env:APP_DATA_INIT_SAMPLE_DATA="true"`
  - Bash: `export APP_DATA_INIT_SAMPLE_DATA=true`
- Or start the live feed from the UI.

### Live feed does not update

**Checks**:

1. Backend is running on port 8080.
2. `/api/timeline/live/stream` is reachable.
3. Vite proxy is configured in `frontend/vite.config.ts`.

## Common Errors

### Port 8080 Already in Use

PowerShell: `netstat -ano | findstr :8080` then `taskkill /PID <process-id> /F`

Bash/macOS: `lsof -i :8080` then `kill -9 <PID>`

Or change the port in `application.yml`:

```yaml
server:
  port: 8081
```

### Frontend Can't Connect to Backend

1. Verify backend is running: http://localhost:8080/api/timeline/ems
2. Check CORS is enabled (controllers already allow `*` in dev).
3. Verify Vite proxy is correct in `frontend/vite.config.ts`.

### Maven Build Fails (Java version mismatch)

1. Verify Java 21 is installed: `java -version`
2. Set `JAVA_HOME` to Java 21
3. Clear Maven cache: `mvn clean`

### npm Install Fails

```bash
cd frontend && rm -rf node_modules package-lock.json && npm install
```

## Testing the AI Integration

### Test 1: Backend AI endpoint

```bash
curl -X POST http://localhost:8080/api/ai/chat -H "Content-Type: application/json" -d '{"message":"Show me all EMs"}'
```

Expected response: JSON with AI response text and a sessionId.

### Test 2: Timeline endpoint

```bash
curl http://localhost:8080/api/timeline/ems
```

If sample data is enabled or live feed is running, you should see EMs with nested SMs and CMs.

## Speech-to-Text Issues

### Whisper server not available

**Symptom**: Speech health check returns `{"available": false}`

**Solution**:

1. Start the Whisper server:
   - PowerShell: `.\start-whisper.ps1`
   - Bash: `./start-whisper.sh`
   - Or manually: `docker run -d --name speaches -p 8000:8000 -v hf-hub-cache:/home/ubuntu/.cache/huggingface/hub ghcr.io/speaches-ai/speaches:latest-cpu`

2. Verify it's running: `curl http://localhost:8000/health`

### Model not installed

**Symptom**: Error `Model 'Systran/faster-whisper-small' is not installed locally`

**Solution**: Download the model:
```bash
curl -X POST http://localhost:8000/v1/models/Systran/faster-whisper-small --max-time 600
```

### Microphone permission denied

**Symptom**: "Microphone permission denied" error in browser

**Solution**:
1. Click the lock icon in the browser address bar
2. Allow microphone access for localhost:3000
3. Refresh the page

### Transcription returns empty

**Checks**:
1. Verify Whisper model is loaded: `curl http://localhost:8000/v1/models`
2. Check backend logs for transcription errors
3. Try a longer recording (very short audio may fail)

### Speech settings popup hidden behind timeline

**Symptom**: Gear icon dropdown appears behind other elements

**Solution**: This was fixed by using `position: fixed` with `z-index: 2001`. Update to the latest code.

## Model Selection Issues

### No models in dropdown

**Symptom**: Model dropdown is empty

**Solution**:
1. Check API key is valid
2. Click refresh button (↻) to reload models
3. Check backend logs for API errors

### Model doesn't support tools

**Symptom**: AI doesn't call tools, just describes what it would do

**Solution**:
1. Enable "Tool Capable" filter checkbox
2. Choose a model that supports function calling
3. Free models may have limited tool support

## Still Having Issues?

1. Check backend logs for specific error messages
2. Verify API key and base URL
3. Try a different OpenRouter model
4. Check OpenRouter status: https://openrouter.ai/status
5. For speech issues, check Whisper server logs: `docker logs speaches`
