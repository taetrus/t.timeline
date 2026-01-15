# Troubleshooting Guide

## AI Chat Issues

### 401/403 from OpenRouter or Company LLM

**Symptom**: AI chat returns authorization errors.

**Solution**:

1. Confirm environment variables are set:
   ```bash
   set OPENAI_API_KEY=your-api-key
   set OPENAI_BASE_URL=https://openrouter.ai/api
   set OPENAI_MODEL=xiaomi/mimo-v2-flash:free
   ```

2. Restart the backend after setting variables.

### 405 Errors with OpenRouter

**Symptom**: OpenRouter returns `HTTP 405` when chat is invoked.

**Solution**:

- Make sure the `openrouter` profile is active (default).
- Verify `app.openrouter.enabled=true` in `application-openrouter.yml`.
- Ensure you are using the `/api/ai/chat` endpoint and not the OpenRouter endpoint directly.

### Using LMStudio Instead

If you have a local LMStudio server running:

```bash
set SPRING_PROFILES_ACTIVE=lmstudio
set LMSTUDIO_MODEL=liquid/lfm2.5-1.2b
```

Restart the backend.

## Timeline Data Issues

### Timeline shows no data

**Cause**: Sample data is disabled and no live feed is running.

**Fix**:

- Enable sample data:
  ```bash
  set APP_DATA_INIT_SAMPLE_DATA=true
  ```
- Or start the live feed from the UI.

### Live feed does not update

**Checks**:

1. Backend is running on port 8080.
2. `/api/timeline/live/stream` is reachable.
3. Vite proxy is configured in `frontend/vite.config.ts`.

## Common Errors

### Port 8080 Already in Use

```bash
netstat -ano | findstr :8080
taskkill /PID <process-id> /F
```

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
cd frontend
rm -rf node_modules package-lock.json
npm install
```

## Testing the AI Integration

### Test 1: Backend AI endpoint

```bash
curl -X POST http://localhost:8080/api/ai/chat ^
  -H "Content-Type: application/json" ^
  -d "{\"message\":\"Show me all EMs\"}"
```

Expected response: JSON with AI response text and a sessionId.

### Test 2: Timeline endpoint

```bash
curl http://localhost:8080/api/timeline/ems
```

If sample data is enabled or live feed is running, you should see EMs with nested SMs and CMs.

## Still Having Issues?

1. Check backend logs for specific error messages
2. Verify API key and base URL
3. Try a different OpenRouter model
4. Check OpenRouter status: https://openrouter.ai/status
