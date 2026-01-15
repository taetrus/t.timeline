# Quick Start Guide

This guide will help you get the Timeline Viewer up and running quickly.

## Prerequisites Check

Before starting, ensure you have:

- [ ] Java 21 or higher installed (`java -version`)
- [ ] Maven 3.8+ installed (`mvn -version`)
- [ ] Node.js 18+ installed (`node -version`)
- [ ] npm installed (`npm -version`)
- [ ] An OpenRouter API key or access to your company's LLM endpoint (optional for AI chat)

## Step-by-Step Setup

### 1. Environment Configuration

**OpenRouter (default profile)**

PowerShell:

```powershell
$env:OPENAI_API_KEY="your-api-key-here"
$env:OPENAI_BASE_URL="https://openrouter.ai/api"
$env:OPENAI_MODEL="xiaomi/mimo-v2-flash:free"
```

**LMStudio (local profile)**

```powershell
$env:SPRING_PROFILES_ACTIVE="lmstudio"
$env:LMSTUDIO_MODEL="liquid/lfm2.5-1.2b"
```

**Optional: enable sample data**

```powershell
$env:APP_DATA_INIT_SAMPLE_DATA="true"
```

If you skip AI configuration, the timeline UI still works, but chat requests will fail until you add credentials.

### 2. Start the Backend

**Option A: Using the run script (Windows)**
```bash
run-backend.bat
```

**Option B: Manual start**
```bash
mvn spring-boot:run
```

Wait for the message: `Started TimelineApplication in X seconds`

The backend will be available at: `http://localhost:8080`

### 3. Start the Frontend

**Open a NEW terminal** (keep the backend running)

**Option A: Using the run script (Windows)**
```bash
run-frontend.bat
```

**Option B: Manual start**
```bash
cd frontend
npm install  # First time only
npm run dev
```

The frontend will be available at: `http://localhost:3000`

### 4. Access the Application

Open your browser to: **http://localhost:3000**

You should see:
- Timeline graph area on the left
- Live Feed controls above the graph
- AI chat panel on the right

If you did not enable sample data, start the Live Feed to generate data on the fly.

## Testing the AI Integration

Try these example queries in the chat panel:

1. **"Show me all EMs"**
   - The AI will call `getAllEMs()` and list entities like E1 and E2

2. **"What state machines are there for E1?"**
   - The AI will call `getSMsForEM(1)` and list SMs

3. **"Get all concurrent modes for SM with ID 2"**
   - The AI will call `getCMsForSM(2)` and list CMs

4. **"Create a new entity called E3"**
   - The AI will call `createEM("E3")` and create a new EM
   - The timeline will refresh automatically

## Verifying the Setup

### Backend Health Check

Visit: http://localhost:8080/api/timeline/ems

If sample data is enabled, you should see JSON with EMs and their SMs/CMs.

### Frontend Health Check

Visit: http://localhost:3000

You should see:
- The Live Feed panel
- A timeline graph (with data if sample data or live feed is running)
- A chat panel on the right side

### Live Feed Check

1. Click **Start** in the Live Feed panel
2. Watch new EMs/SMs/CMs appear over time
3. Adjust the speed slider to see faster or slower generation

### AI Integration Check

1. Open the chat panel
2. Type: "Show me all EMs"
3. Click "Send"
4. You should get a response from the AI listing the EMs

## Troubleshooting

### Backend Issues

**Error: "OPENAI_API_KEY is not set"**
- Solution: Set the environment variable (see Step 1)
- Restart the backend after setting the variable

**Error: Port 8080 already in use**
- Solution: Kill the process using port 8080 or change the port in `application.yml`

**Error: Cannot connect to database**
- Solution: H2 is in-memory, this shouldn't happen. Check if Java is installed correctly.

### Frontend Issues

**Error: "Cannot connect to backend"**
- Solution: Make sure the backend is running on port 8080
- Check `frontend/vite.config.ts` proxy settings

**Blank page**
- Solution: Check browser console for errors (F12)
- Make sure you ran `npm install` in the frontend directory

**Build errors**
- Solution: Delete `node_modules` and `package-lock.json`, then run `npm install` again

### AI Integration Issues

**Error: "Failed to process your request"**
- Check that your API key is valid
- Check that the base URL is correct
- Check backend logs for detailed error messages

**AI not calling tools**
- Make sure you're using a tool-calling capable model
- Check that the model name is correct
- Some free models may not support tool calling well

## Next Steps

Once everything is working:

1. **Explore the Timeline**: Click on different SMs and CMs
2. **Use the Live Feed**: Generate data and observe timing behavior
3. **Chat with the AI**: Try creating new EMs, SMs, and CMs
4. **Customize**: Modify the data model or add new tools for the AI

## API Endpoints Reference

Base URL: `http://localhost:8080`

### Timeline Endpoints
- `GET /api/timeline/ems` - Get all EMs
- `GET /api/timeline/ems/{id}` - Get EM by ID
- `POST /api/timeline/ems` - Create new EM
- `POST /api/timeline/sms` - Create new SM
- `POST /api/timeline/cms` - Create new CM

### Live Feed Endpoints
- `GET /api/timeline/live/stream` - SSE live stream
- `POST /api/timeline/live/start` - Start generation
- `POST /api/timeline/live/stop` - Stop generation
- `POST /api/timeline/live/reset` - Reset live data

### AI Endpoints
- `POST /api/ai/chat` - Chat with AI assistant

## Development Tips

### Hot Reload

- **Backend**: Use Spring Boot DevTools for auto-restart
- **Frontend**: Vite provides hot module replacement (HMR) automatically

### Database Console

H2 Console is enabled at: http://localhost:8080/h2-console

Connection settings:
- JDBC URL: `jdbc:h2:mem:timelinedb`
- Username: `sa`
- Password: (leave empty)

### Viewing Logs

**Backend logs**: Check the terminal where you ran `mvn spring-boot:run`

**Frontend logs**: Check browser console (F12)

## Support

For issues or questions:
1. Check the main `README.md` for detailed documentation
2. Review the code in `src/main/java/com/kk/timeline/`
3. Check Spring AI documentation: https://docs.spring.io/spring-ai/reference/

Happy coding!
