# AI Integration Status

## Current Status

AI chat is implemented and works when configured with OpenRouter or LMStudio. Timeline visualization and live feed are fully functional without AI credentials.

## Required Configuration

### OpenRouter (default profile)

```powershell
$env:OPENAI_API_KEY="your-openrouter-api-key"
$env:OPENAI_BASE_URL="https://openrouter.ai/api"
$env:OPENAI_MODEL="xiaomi/mimo-v2-flash:free"
```

OpenRouter-specific headers are added automatically when `app.openrouter.enabled=true` via `ChatClientConfiguration`.

### LMStudio (local profile)

```powershell
$env:SPRING_PROFILES_ACTIVE="lmstudio"
$env:LMSTUDIO_MODEL="liquid/lfm2.5-1.2b"
```

## Using the Application Without AI

If you skip AI configuration:

- Timeline visualization works.
- Live feed works (start/stop/reset/speed).
- Chat panel returns errors until API credentials are provided.

## Quick Test

1. **Start Backend**:
   ```bash
   mvn spring-boot:run
   ```

2. **Test API**:
   ```bash
   curl http://localhost:8080/api/timeline/ems
   ```
   If sample data is enabled, you should see JSON with EMs and their timelines.

3. **Start Frontend**:
   ```bash
   cd frontend
   npm install
   npm run dev
   ```

4. **Open Browser**: http://localhost:3000
   - The timeline graph renders (with data if sample data or live feed is running).
   - The Live Feed panel controls live generation.

## Common Issues

**AI chat returns 401/403**
- Ensure `OPENAI_API_KEY` is set correctly.
- Confirm `OPENAI_BASE_URL` points to OpenRouter or your compatible endpoint.

**AI chat returns 405**
- Verify OpenRouter headers are enabled (default `openrouter` profile).
- Confirm `app.openrouter.enabled=true` in `application-openrouter.yml`.

**No data appears in timeline**
- Enable sample data (`APP_DATA_INIT_SAMPLE_DATA=true`) or start the live feed.

## Summary

- **Timeline application**: Working
- **Live feed**: Working
- **AI Chat**: Works with correct profile and API configuration
