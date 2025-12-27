# Quick Start Guide

This guide will help you get the Timeline Viewer up and running quickly.

## Prerequisites Check

Before starting, ensure you have:

- [ ] Java 21 or higher installed (`java -version`)
- [ ] Maven 3.8+ installed (`mvn -version`)
- [ ] Node.js 18+ installed (`node -version`)
- [ ] npm installed (`npm -version`)
- [ ] An OpenRouter API key OR access to your company's LLM endpoint

## Step-by-Step Setup

### 1. Environment Configuration

**Option A: Using the setup script (Windows)**

Run the setup script and follow the prompts:
```bash
setup-env.bat
```

**Option B: Manual setup**

Set environment variables in your terminal:

**Windows (Command Prompt):**
```cmd
set OPENAI_API_KEY=your-api-key-here
set OPENAI_BASE_URL=https://openrouter.ai/api/v1
set OPENAI_MODEL=qwen/qvq-72b-preview
```

**Windows (PowerShell):**
```powershell
$env:OPENAI_API_KEY="your-api-key-here"
$env:OPENAI_BASE_URL="https://openrouter.ai/api/v1"
$env:OPENAI_MODEL="qwen/qvq-72b-preview"
```

**For company LLM endpoints:**
```cmd
set OPENAI_API_KEY=your-company-api-key
set OPENAI_BASE_URL=https://your-company-llm.com/v1
set OPENAI_MODEL=your-model-name
```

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
- Timeline graph with 2 entities (E1, E2)
- Multiple state machines (SM1-SM5)
- Concurrent modes (CM1-CM4)
- AI chat panel on the right

## Testing the AI Integration

Try these example queries in the chat panel:

1. **"Show me all entities"**
   - The AI will call `getAllEntities()` and show you E1 and E2

2. **"What state machines are there for E1?"**
   - The AI will call `getStateMachinesForEntity(1)` and list SM1, SM2, SM3

3. **"Get all concurrent modes for state machine with ID 2"**
   - The AI will call `getConcurrentModesForStateMachine(2)` and show CM1

4. **"Create a new entity called E3"**
   - The AI will call `createEntity("E3")` and create a new entity
   - The timeline will refresh automatically

## Verifying the Setup

### Backend Health Check

Visit: http://localhost:8080/api/timeline/entities

You should see JSON with 2 entities and their state machines.

### Frontend Health Check

Visit: http://localhost:3000

You should see:
- A purple/blue gradient header
- A timeline graph with colored bars
- A chat panel on the right side

### AI Integration Check

1. Open the chat panel
2. Type: "Show me all entities"
3. Click "Send"
4. You should get a response from the AI listing the entities

## Troubleshooting

### Backend Issues

**Error: "OPENAI_API_KEY is not set"**
- Solution: Set the environment variable (see Step 1)
- Restart the backend after setting the variable

**Error: Port 8080 already in use**
- Solution: Kill the process using port 8080 or change the port in `application.properties`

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

1. **Explore the Timeline**: Click on different state machines and concurrent modes
2. **Chat with the AI**: Try creating new entities, state machines, and concurrent modes
3. **Check the Code**: Review the backend services and frontend components
4. **Customize**: Modify the data model or add new tools for the AI

## API Endpoints Reference

Base URL: `http://localhost:8080`

### Timeline Endpoints
- `GET /api/timeline/entities` - Get all entities
- `GET /api/timeline/entities/{id}` - Get entity by ID
- `POST /api/timeline/entities` - Create new entity
- `POST /api/timeline/state-machines` - Create new state machine
- `POST /api/timeline/concurrent-modes` - Create new concurrent mode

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

**Frontend logs**: Check browser console (F12 → Console tab)

## Support

For issues or questions:
1. Check the main README.md for detailed documentation
2. Review the code in `src/main/java/com/kk/timeline/`
3. Check Spring AI documentation: https://docs.spring.io/spring-ai/reference/

Happy coding!
