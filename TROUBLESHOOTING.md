# Troubleshooting Guide

## AI Chat Issues

### HTTP 405 Error with OpenRouter

**Symptom**: Getting `HTTP 405 - No response body available` when using the AI chat.

**Solution**:

1. **Use the correct model name**. The configuration has been updated to use `mistralai/mistral-7b-instruct:free` which is a free model that works well with OpenRouter.

2. **Set your API key**:
   ```bash
   set OPENAI_API_KEY=your-openrouter-api-key
   ```

3. **Restart the backend** after setting the API key:
   ```bash
   mvn spring-boot:run
   ```

4. **Test with curl** to verify your API key works:
   ```bash
   curl https://openrouter.ai/api/v1/chat/completions ^
     -H "Authorization: Bearer YOUR_API_KEY" ^
     -H "Content-Type: application/json" ^
     -H "HTTP-Referer: https://github.com/your-repo" ^
     -d "{\"model\":\"mistralai/mistral-7b-instruct:free\",\"messages\":[{\"role\":\"user\",\"content\":\"Hello\"}]}"
   ```

### Alternative: Use Without AI

If you don't want to use the AI chat feature, you can still use the application:

1. The timeline visualization works independently
2. Use the REST API directly:
   - `GET /api/timeline/entities` - View all timeline data
   - `POST /api/timeline/entities` - Create new entities
   - etc.

3. Simply don't use the chat panel in the UI

### Using Company LLM Instead of OpenRouter

If you have access to your company's LLM endpoint:

```bash
set OPENAI_API_KEY=your-company-api-key
set OPENAI_BASE_URL=https://your-company-llm.com/v1
set OPENAI_MODEL=your-model-name
```

Then restart the backend.

## Common Errors

### Port 8080 Already in Use

**Error**: `Port 8080 was already in use`

**Solution**:
```bash
# Find and kill the process using port 8080
netstat -ano | findstr :8080
taskkill /PID <process-id> /F
```

Or change the port in `application.properties`:
```properties
server.port=8081
```

### Frontend Can't Connect to Backend

**Symptom**: Frontend shows connection errors

**Solution**:
1. Verify backend is running: http://localhost:8080/api/timeline/entities
2. Check CORS is enabled (already configured in controllers)
3. Verify Vite proxy is correct in `frontend/vite.config.ts`

### Database Errors

**Symptom**: H2 database errors on startup

**Solution**:
1. Delete any existing `.db` files
2. Restart the application (H2 is in-memory, resets on restart)
3. Check logs for specific errors

### Maven Build Fails

**Error**: Java version mismatch

**Solution**:
1. Verify Java 17 is installed: `java -version`
2. Set JAVA_HOME to Java 17
3. Clear Maven cache: `mvn clean`

### Frontend Build Errors

**Error**: npm install fails

**Solution**:
```bash
cd frontend
rm -rf node_modules package-lock.json
npm install
```

## OpenRouter-Specific Notes

### Recommended Free Models

These models work well and are free on OpenRouter:

1. `mistralai/mistral-7b-instruct:free` (default)
2. `google/gemma-7b-it:free`
3. `meta-llama/llama-3-8b-instruct:free`

### Required Headers for OpenRouter

OpenRouter requires these additional headers (automatically added by `OpenRouterConfig`):

- `HTTP-Referer`: Your application URL
- `X-Title`: Your application name

### Rate Limits

Free tier has rate limits:
- 10 requests per minute
- 200 requests per day

If you hit rate limits, wait a minute and try again.

## Testing the AI Integration

### Test 1: Direct API Call

Test if OpenRouter is working:

```bash
curl https://openrouter.ai/api/v1/chat/completions ^
  -H "Authorization: Bearer YOUR_API_KEY" ^
  -H "Content-Type: application/json" ^
  -H "HTTP-Referer: https://github.com/your-repo" ^
  -d "{\"model\":\"mistralai/mistral-7b-instruct:free\",\"messages\":[{\"role\":\"user\",\"content\":\"Say hello\"}]}"
```

Expected response: JSON with a message from the model

### Test 2: Backend API Call

Test the backend AI endpoint:

```bash
curl -X POST http://localhost:8080/api/ai/chat ^
  -H "Content-Type: application/json" ^
  -d "{\"message\":\"Show me all entities\"}"
```

Expected response: JSON with AI response about entities

### Test 3: Frontend Chat

1. Open http://localhost:3000
2. Click on an example query or type a message
3. Should see AI response in the chat panel

## Getting Help

### Check Logs

Backend logs show detailed error messages. Look for:
- API key validation errors
- Network connection issues
- Model availability errors

### Verify Configuration

Check your environment variables:
```bash
echo %OPENAI_API_KEY%
echo %OPENAI_BASE_URL%
echo %OPENAI_MODEL%
```

### Test Without AI

To verify the rest of the application works:
1. Comment out the AI-related code in `AIController`
2. Or simply don't use the chat feature
3. The timeline visualization works independently

## Still Having Issues?

1. Check the backend logs for specific error messages
2. Verify your OpenRouter API key is valid
3. Try a different model from the free tier
4. Test with curl to isolate the issue
5. Check OpenRouter status: https://openrouter.ai/status

## Working Configuration Example

Here's a known working configuration:

**Environment**:
```bash
set OPENAI_API_KEY=sk-or-v1-xxxxx (your actual key)
set OPENAI_BASE_URL=https://openrouter.ai/api/v1
set OPENAI_MODEL=mistralai/mistral-7b-instruct:free
```

**Backend**: Running on port 8080
**Frontend**: Running on port 3000
**Model**: Mistral 7B Instruct (free)

With this setup, the AI chat should work correctly.
