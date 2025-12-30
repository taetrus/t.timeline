# CLAUDE.md - AI Assistant Guide for Timeline Viewer

## Project Overview

**Timeline Viewer** is an AI-powered hierarchical state machine tracking system with timeline visualization and natural language query capabilities. The application combines Spring Boot backend with Spring AI function calling, React/TypeScript frontend, and OpenRouter API integration for LLM-based interactions.

### Key Information

- **Repository**: t.timeline
- **Primary Language**: Java 21 (Backend), TypeScript (Frontend)
- **Framework**: Spring Boot 3.5.9, Spring AI 1.1.2, React 18
- **Database**: H2 (in-memory)
- **AI Integration**: Spring AI with OpenRouter API
- **Build Tools**: Maven (backend), Vite (frontend)

### Purpose

Track hierarchical time-bound intervals for entities through:
- **E (Entity)**: Top-level tracked objects (e.g., production runs, build pipelines, patient visits)
- **SM (State Machine)**: Non-overlapping time intervals belonging to entities (e.g., processing stages)
- **CM (Concurrent Mode)**: Nested intervals within SMs that may extend beyond parent boundaries

## Codebase Structure

```
t.timeline/
├── src/main/java/com/kk/timeline/
│   ├── TimelineApplication.java          # Spring Boot main entry point
│   ├── domain/                            # JPA entities
│   │   ├── E.java                        # Entity model
│   │   ├── SM.java                       # State Machine model
│   │   ├── CM.java                       # Concurrent Mode model
│   │   └── S.java                        # Sensor data (unused in UI)
│   ├── repository/                        # Spring Data JPA repositories
│   │   ├── ERepository.java              # Entity queries
│   │   ├── SMRepository.java             # SM queries (overlap detection)
│   │   ├── CMRepository.java             # CM queries (overlap detection)
│   │   └── SRepository.java
│   ├── service/                           # Business logic
│   │   └── TimelineService.java          # CRUD + validation (CRITICAL)
│   ├── ai/                                # AI integration (Spring AI)
│   │   ├── TimelineAIService.java        # Main AI service with function calling
│   │   ├── TimelineFunctions.java        # Function definitions (7 tools)
│   │   ├── ToolRegistry.java             # Legacy tool registry
│   │   └── ToolDefinition.java           # Tool metadata
│   ├── controller/                        # REST API
│   │   ├── TimelineController.java       # Timeline CRUD endpoints
│   │   └── AIController.java             # AI chat endpoint
│   ├── config/                            # Configuration
│   │   ├── DataInitializer.java          # Test data generator (8 entities)
│   │   ├── ChatClientConfiguration.java  # ChatClient bean + headers
│   │   ├── OpenRouterHeadersProperties.java  # Config properties
│   │   ├── OpenRouterHeaderInterceptor.java  # HTTP interceptor
│   │   └── RestClientConfig.java         # RestClient customization
│   └── dto/                               # Data Transfer Objects (if present)
│
├── src/main/resources/
│   └── application.yml                    # Spring Boot config + AI settings
│
├── frontend/                              # React + TypeScript
│   ├── src/
│   │   ├── main.tsx                      # React entry point
│   │   ├── App.tsx                       # Main component
│   │   ├── types.ts                      # TypeScript types (E, SM, CM)
│   │   ├── api.ts                        # Axios API client
│   │   └── components/
│   │       ├── TimelineGraph.tsx         # SVG timeline visualization
│   │       └── ChatPanel.tsx             # AI chat interface
│   ├── vite.config.ts                    # Vite config with proxy
│   └── package.json                      # npm dependencies
│
├── pom.xml                                # Maven config
├── README.md                              # Main documentation
├── PROJECT_STRUCTURE.md                   # Detailed structure guide
├── AI_INTEGRATION_GUIDE.md                # AI architecture details
├── AI_FUNCTION_CALLING.md                 # Function calling implementation
├── TIME_SCALE_UPDATE.md                   # Recent time scale changes
├── QUICKSTART.md                          # Setup guide
└── TROUBLESHOOTING.md                     # Common issues

```

## Domain Model & Business Rules

### Critical Constraints

**IMPORTANT**: These rules are enforced in `TimelineService.java` - understand them before modifying code:

#### 1. State Machines (SM)
- **Non-overlapping**: Multiple SMs per entity CANNOT overlap in time
- **Contiguous**: SMs should be contiguous (SM2 starts where SM1 ends)
- **Format**: `[startTime, endTime)` - inclusive start, exclusive end
- **Duration**: Typically 5-12 minutes with seconds precision
- **Validation**: `smRepository.findOverlappingSMs()` checks for conflicts

#### 2. Concurrent Modes (CM)
- **Start constraint**: CM must start at or after parent SM start time
- **Extension allowed**: CMs MAY extend beyond parent SM end time (30% do in test data)
- **Non-overlapping**: At most one CM active at any instant per SM
- **Duration**: Typically 60-80% of parent SM duration
- **Validation**: `cmRepository.findOverlappingCMs()` checks for conflicts

#### 3. Time Scale (Updated 2024-12-28)
- **Precision**: Seconds (ISO-8601: `2024-01-01T10:00:00Z`)
- **Scale**: Minutes/seconds, NOT days
- **Entity duration**: 15-45 minutes total per entity
- **Display format**: `HH:MM:SS` in frontend

### Data Model Classes

**E.java** (Entity):
```java
@Entity
public class E {
    private Long id;
    private String name;  // e.g., "E1", "E2"
    // One-to-many relationship with SMs
}
```

**SM.java** (State Machine):
```java
@Entity
public class SM {
    private Long id;
    private Long eId;           // Foreign key to E
    private String name;        // e.g., "SM1"
    private Instant startTime;
    private Instant endTime;
    // One-to-many relationship with CMs
}
```

**CM.java** (Concurrent Mode):
```java
@Entity
public class CM {
    private Long id;
    private Long smId;          // Foreign key to SM
    private String name;        // e.g., "CM1"
    private Instant startTime;
    private Instant endTime;
    // May extend beyond SM.endTime
}
```

## AI Integration Architecture

### Current Implementation: Spring AI Function Calling (1.1.2)

The application uses **function calling** (NOT context-based prompting) to enable the LLM to interact with timeline data.

#### Available Functions (TimelineFunctions.java)

1. **getAllEntities** → `List<E>` - Get all entities
2. **getEntityById** → `E` - Get specific entity by ID
3. **getStateMachinesForEntity** → `List<SM>` - Get SMs for entity
4. **getConcurrentModesForStateMachine** → `List<CM>` - Get CMs for SM
5. **createEntity** → `E` - Create new entity
6. **createStateMachine** → `SM` - Create new SM (validates constraints)
7. **createConcurrentMode** → `CM` - Create new CM (validates constraints)

#### Function Calling Flow

```
User Query → AIController → TimelineAIService.chat()
    ↓
Build Prompt with Messages (SystemMessage, UserMessage)
    ↓
Configure OpenAiChatOptions with:
  - .model(), .temperature(), .maxTokens()
  - .toolNames() - registers function bean names for LLM to call
    ↓
chatModel.call(prompt)
    ↓
LLM decides which function(s) to call
    ↓
Spring AI resolves and invokes Java function via bean name
    ↓
Function queries TimelineService → Repository → Database
    ↓
Result returned to LLM → LLM generates response → User
    ↓
Extract response: chatResponse.getResult().getOutput().getText()
```

**How Tool Registration Works (Spring AI 1.1.2):**
- Function `@Bean` methods that return `Function<Request, Response>` are defined in `TimelineFunctions.java`
- The bean **method name** becomes the function/tool name (e.g., `getAllEntities`)
- The `@Description` annotation provides the function description to the LLM
- Jackson annotations on request DTOs generate JSON schemas
- Bean names must be registered using `.toolNames()` in `OpenAiChatOptions` for the LLM to invoke them
- Spring AI's `SpringBeanToolCallbackResolver` dynamically resolves and wraps these beans at runtime

#### Key Files for AI Integration

- **`TimelineAIService.java`**: Main service, uses ChatModel with auto-discovered functions
- **`TimelineFunctions.java`**: Defines 7 functions as @Bean + @Description (auto-discovered)
- **`ChatClientConfiguration.java`**: Configures RestClientCustomizer for OpenRouter headers (ChatModel is auto-configured)
- **`OpenRouterHeadersProperties.java`**: Configures HTTP-Referer and X-Title headers (REQUIRED by OpenRouter)
- **`application.yml`**: AI config (api-key, base-url, model, temperature, max-tokens)
- **`pom.xml`**: Uses `spring-ai-starter-model-openai` for auto-configuration

### OpenRouter Integration Pattern (CRITICAL)

**Problem Solved**: OpenRouter requires `HTTP-Referer` and `X-Title` headers, or returns HTTP 405.

**Solution**: Use `RestClientCustomizer` bean to inject headers globally:

```java
@Bean
public RestClientCustomizer openRouterHeaders(OpenRouterHeadersProperties properties) {
    return restClientBuilder -> {
        restClientBuilder.defaultHeader("HTTP-Referer", properties.referer());
        restClientBuilder.defaultHeader("X-Title", properties.title());
    };
}
```

**Why it works**: Spring Boot auto-applies `RestClientCustomizer` to ALL RestClient instances, including those created internally by Spring AI.

### Model Compatibility

**Function calling support required**:
- ✅ `openai/gpt-4-turbo` (best)
- ✅ `openai/gpt-3.5-turbo` (good, cheaper)
- ✅ `anthropic/claude-3-sonnet` (excellent)
- ⚠️ `mistralai/devstral-2512:free` (limited support - current default)

**Note**: Free models may not support function calling well. Use GPT-3.5-turbo or better for production.

## Development Workflows

### 1. Starting the Application

**Backend** (port 8080):
```bash
# Set environment variables first
export OPENAI_API_KEY="your-openrouter-key"
export OPENAI_BASE_URL="https://openrouter.ai/api"
export OPENAI_MODEL="mistralai/devstral-2512:free"

# Start backend
mvn spring-boot:run
```

**Frontend** (port 3000):
```bash
cd frontend
npm install  # First time only
npm run dev
```

### 2. Adding New AI Functions

**Step-by-step**:

1. Add method to `TimelineService.java` (business logic)
2. Create request DTO with Jackson annotations:
   ```java
   @JsonClassDescription("Request description")
   public record MyRequest(
       @JsonProperty(required = true, value = "param")
       @JsonPropertyDescription("Parameter description")
       String param
   ) {}
   ```
3. Add function to `TimelineFunctions.java`:
   ```java
   @Bean
   @Description("Function description for LLM")
   public Function<MyRequest, MyResult> myFunction() {
       return request -> timelineService.myMethod(request.param());
   }
   ```
4. Register the bean name in `TimelineAIService.java` by adding it to `.toolNames()`:
   ```java
   OpenAiChatOptions options = OpenAiChatOptions.builder()
       .model(model)
       .temperature(temperature)
       .maxTokens(maxTokens)
       .toolNames(
           "getAllEntities",
           "getEntityById",
           // ... other tools ...
           "myFunction"  // Add your new function here
       )
       .build();
   ```
5. Test via chat interface

**Note**: The bean method name (`myFunction`) becomes the function name exposed to the LLM and must match the name in `.toolNames()`.

### 3. Adding REST Endpoints

1. Add method to `TimelineController.java`
2. Use `TimelineService` for business logic
3. Add API call to `frontend/src/api.ts`
4. Use in React components

### 4. Modifying Domain Model

**CAUTION**: Changing E, SM, or CM requires updates to:
- Domain classes (`domain/*.java`)
- Repositories (`repository/*.java`)
- Service layer (`TimelineService.java`)
- Frontend types (`frontend/src/types.ts`)
- API client (`frontend/src/api.ts`)
- AI system prompt (`TimelineAIService.java`)
- Data initializer (`DataInitializer.java`)

### 5. Testing Changes

**Backend**:
```bash
mvn test
mvn spring-boot:run  # Manual testing
```

**Frontend**:
```bash
cd frontend
npm run build  # Check for type errors
npm run dev    # Manual testing
```

**AI Integration**:
- Enable DEBUG logging in `application.yml`:
  ```yaml
  logging:
    level:
      org.springframework.ai: DEBUG
      com.kk.timeline.ai: DEBUG
  ```
- Test queries via chat panel
- Check logs for function invocations

## Key Conventions & Patterns

### 1. Transaction Management
- Use `@Transactional` on service methods
- Read-only queries: `@Transactional(readOnly = true)`
- Data modifications: `@Transactional` (default)

### 2. Error Handling
- Throw `IllegalArgumentException` for invalid input (e.g., entity not found)
- Throw `IllegalStateException` for business rule violations (e.g., overlapping SMs)
- AI service catches exceptions and returns user-friendly messages

### 3. Lombok Usage
- `@RequiredArgsConstructor` for constructor injection
- `@Slf4j` for logging
- Keep constructors implicit

### 4. Validation Pattern
```java
// Check for constraint violations BEFORE saving
List<SM> overlapping = smRepository.findOverlappingSMs(eId, startTime, endTime);
if (!overlapping.isEmpty()) {
    throw new IllegalStateException("Validation error message");
}
// Save if valid
return repository.save(entity);
```

### 5. Frontend API Pattern
```typescript
// api.ts - centralize all API calls
export const api = {
  getEntities: () => axios.get('/api/timeline/entities'),
  createEntity: (name: string) => axios.post('/api/timeline/entities', { name }),
  // ...
};

// Component usage
const { data } = await api.getEntities();
```

### 6. Time Handling
- **Always use `Instant`** for time values (not `LocalDateTime`)
- **Format**: ISO-8601 (`2024-01-01T10:00:00Z`)
- **Frontend**: Convert to `HH:MM:SS` for display
- **AI**: System prompt explains time scale to LLM

## Recent Changes & Important Notes

### Time Scale Update (2024-12-28)
- ✅ Changed from day-scale to minute/second precision
- ✅ Updated test data: 5-45 minute durations per entity
- ✅ CMs can now extend beyond SM boundaries (30% probability)
- ✅ Frontend displays `HH:MM:SS` format
- ✅ AI system prompt updated to reflect new constraints

**Impact**: All existing documentation references to "days" should be interpreted as "minutes/seconds" in current implementation.

### Spring AI Version
- **Current**: Spring AI 1.1.2 (stable release)
- **Note**: Function calling API is stable and production-ready
- **Core Package**: `org.springframework.ai.chat.model.ChatModel`
- **Key Classes**:
  - `ChatModel` - Main interface for chat interactions
  - `Prompt` - Wraps messages and options
  - `SystemMessage`, `UserMessage` - Message types
  - `ChatResponse` - Contains LLM response
  - `OpenAiChatOptions` - Configure model, temperature, functions
- **Function Calling**: Auto-discovered from @Bean methods returning Function<T, R> with @Description

### OpenRouter Configuration
- **Headers required**: HTTP-Referer, X-Title
- **Error if missing**: HTTP 405 Method Not Allowed
- **Solution**: RestClientCustomizer pattern (see AI Integration section)

## Common Pitfalls & How to Avoid Them

### 1. Violating SM Non-Overlap Constraint
❌ **Wrong**: Creating SM2 that overlaps with SM1 for same entity
```java
// E1 has SM1: [10:00 - 10:10]
createStateMachine(1L, "SM2", "10:05", "10:15");  // FAILS
```

✅ **Correct**: Ensure contiguous, non-overlapping intervals
```java
createStateMachine(1L, "SM2", "10:10", "10:20");  // OK
```

### 2. Function Name Mismatches
❌ **Wrong**: Using unclear or generic bean names
```java
@Bean
@Description("Get entities")
public Function<EmptyRequest, List<E>> getData() { ... }  // Unclear name
```

✅ **Correct**: Use descriptive bean method names
```java
@Bean
@Description("Get all entities in the timeline system")
public Function<EmptyRequest, List<E>> getAllEntities() { ... }  // Clear, specific name
```

**Note**: The bean method name becomes the function name. LLMs may sometimes transform names (e.g., `getAllEntities` → `get_all_entities`). Use clear, consistent naming to avoid issues.

### 3. Incorrect Time Format
❌ **Wrong**: Using LocalDateTime or formatted strings
```java
Instant time = Instant.parse("2024-01-01 10:00:00");  // FAILS
```

✅ **Correct**: Use ISO-8601 format
```java
Instant time = Instant.parse("2024-01-01T10:00:00Z");  // OK
```

### 4. Missing OpenRouter Headers
❌ **Wrong**: Making direct OpenAI API calls without RestClientCustomizer
```java
RestTemplate restTemplate = new RestTemplate();
// Missing HTTP-Referer and X-Title → HTTP 405
```

✅ **Correct**: Use ChatModel which has customizer applied
```java
chatModel.call(prompt);  // RestClientCustomizer automatically adds headers
```

### 5. Mutating Domain Objects Without Transactions
❌ **Wrong**: Direct repository operations in controller
```java
@PostMapping("/entities")
public E create(@RequestBody String name) {
    return eRepository.save(new E(name));  // BAD
}
```

✅ **Correct**: Always use service layer with @Transactional
```java
@PostMapping("/entities")
public E create(@RequestBody String name) {
    return timelineService.createEntity(name);  // GOOD
}
```

## Testing Strategies

### Manual Testing Checklist

**Backend**:
- [ ] `mvn clean install` builds successfully
- [ ] `mvn spring-boot:run` starts without errors
- [ ] H2 console accessible at `http://localhost:8080/h2-console`
- [ ] `/api/timeline/entities` returns JSON with 8 entities

**Frontend**:
- [ ] `npm run build` completes without type errors
- [ ] `npm run dev` starts on port 3000
- [ ] Timeline graph renders with entities/SMs/CMs
- [ ] Chat panel sends and receives messages

**AI Integration**:
- [ ] Query "Show me all entities" returns list of 8 entities
- [ ] Query "What SMs does E1 have?" calls getStateMachinesForEntity
- [ ] Command "Create entity E9" creates new entity
- [ ] Logs show function calls: `Processing chat message with function calling`

### Example Test Queries

**Query functions**:
```
"How many entities are there?"
"Show me all SMs for E1"
"What CMs are in SM2?"
"Which entity has the most SMs?"
"What's the duration of SM1?"
```

**Create functions**:
```
"Create a new entity called E9"
"Add an SM to E1 from 10:00 to 10:15"
"Create a CM in SM1 from 10:01 to 10:04"
```

**Validation tests** (should fail gracefully):
```
"Create an SM for E1 that overlaps with SM1"  // Should explain constraint
"Add a CM to SM1 that starts before SM1"      // Should explain rule
```

## Environment Configuration

### Required Environment Variables

```bash
# OpenRouter API
export OPENAI_API_KEY="sk-or-v1-..."
export OPENAI_BASE_URL="https://openrouter.ai/api"
export OPENAI_MODEL="mistralai/devstral-2512:free"

# Or company LLM endpoint
export OPENAI_API_KEY="your-company-key"
export OPENAI_BASE_URL="https://company-llm.com/v1"
export OPENAI_MODEL="your-model"
```

### application.yml Configuration

```yaml
spring:
  ai:
    openai:
      api-key: ${OPENAI_API_KEY:your-api-key-here}
      base-url: ${OPENAI_BASE_URL:https://openrouter.ai/api}
      chat:
        options:
          model: ${OPENAI_MODEL:mistralai/devstral-2512:free}
          temperature: 0.7        # Creativity (0.0-1.0)
          max-tokens: 500         # Response length limit

app:
  openrouter:
    referer: https://github.com/timeline-viewer
    title: Timeline Viewer
```

## API Reference

### Timeline REST Endpoints

**Base URL**: `http://localhost:8080/api/timeline`

| Method | Endpoint | Description |
|--------|----------|-------------|
| GET | `/entities` | Get all entities with SMs and CMs |
| GET | `/entities/{id}` | Get specific entity |
| POST | `/entities` | Create entity (body: `{"name": "E9"}`) |
| GET | `/state-machines/{id}` | Get SM by ID |
| POST | `/state-machines` | Create SM |
| GET | `/concurrent-modes/{id}` | Get CM by ID |
| POST | `/concurrent-modes` | Create CM |

### AI Endpoints

| Method | Endpoint | Description |
|--------|----------|-------------|
| POST | `/api/ai/chat` | Chat with AI (body: `{"message": "..."}`) |

**Example**:
```bash
curl -X POST http://localhost:8080/api/ai/chat \
  -H "Content-Type: application/json" \
  -d '{"message": "Show me all entities"}'
```

## Dependencies & Versions

### Backend (pom.xml)
- Spring Boot: 3.5.9
- Spring AI: 1.1.2 (stable)
- Java: 21
- Database: H2 (runtime)
- Lombok: (optional, compile-time)

### Frontend (package.json)
- React: 18
- TypeScript: 5
- Vite: 5
- Axios: (latest)

## Documentation Files Reference

- **README.md**: High-level overview, setup instructions
- **PROJECT_STRUCTURE.md**: Detailed file structure, component interactions
- **AI_INTEGRATION_GUIDE.md**: Deep dive into AI architecture, OpenRouter setup
- **AI_FUNCTION_CALLING.md**: Function calling implementation details
- **TIME_SCALE_UPDATE.md**: Recent time scale changes (days → minutes/seconds)
- **QUICKSTART.md**: Step-by-step setup guide
- **TROUBLESHOOTING.md**: Common issues and solutions
- **CLAUDE.md** (this file): AI assistant guide

## Best Practices for AI Assistants

### When Modifying Code

1. **Read first**: Always read files before modifying them
2. **Understand constraints**: Review domain model rules in this document
3. **Check tests**: Run `mvn test` after changes
4. **Validate business logic**: Ensure changes don't violate SM/CM constraints
5. **Update related files**: If changing domain model, update all dependent files
6. **Test AI integration**: Verify function calling still works after changes

### When Helping Users

1. **Reference line numbers**: Use `file:line` format (e.g., `TimelineService.java:89`)
2. **Explain constraints**: Always mention business rules when relevant
3. **Suggest safe patterns**: Follow existing patterns in codebase
4. **Warn about pitfalls**: Reference "Common Pitfalls" section
5. **Test before confirming**: Verify changes work before marking complete

### When Adding Features

1. **Check existing patterns**: Review similar features first
2. **Follow layers**: Controller → Service → Repository
3. **Add AI function if needed**: Update TimelineFunctions.java
4. **Update frontend if needed**: Modify types.ts, api.ts, components
5. **Document changes**: Update relevant .md files

## Troubleshooting Quick Reference

| Issue | Likely Cause | Solution |
|-------|--------------|----------|
| HTTP 405 from OpenRouter | Missing headers | Check RestClientCustomizer bean |
| Functions not called | Model doesn't support it | Use GPT-3.5-turbo or better |
| Overlapping SM error | Validation constraint | Ensure SMs are contiguous |
| CM validation error | Starts before SM | Ensure CM.startTime >= SM.startTime |
| Frontend connection error | Backend not running | Start backend on port 8080 |
| Build fails | Dependency issue | `mvn clean install` |
| Type errors | Frontend out of sync | Check types.ts matches backend DTOs |

## Git Workflow

### Current Branch
- **Branch**: `claude/claude-md-mjr2u631lm15uqqc-7NnQy`
- **Main branch**: (not specified - check with user)

### Commit Guidelines
1. Write clear, descriptive commit messages
2. Reference issue/task if applicable
3. Test before committing
4. Push to designated branch only

### Recent Commits
```
43a6c3c - ✅ Minute/second precision instead of days...
a9a01e1 - README.md updated
a2fec92 - AI_INTEGRATION_GUIDE.md created, sample size increased
a42449c - .properties replaced with .yaml
```

## Support & Resources

### Internal Documentation
- All .md files in repository root
- Code comments in service layer
- JavaDoc (if present)

### External Resources
- [Spring AI Docs](https://docs.spring.io/spring-ai/reference/)
- [Spring Boot Docs](https://docs.spring.io/spring-boot/docs/current/reference/htmlsingle/)
- [OpenRouter API](https://openrouter.ai/docs)
- [React Docs](https://react.dev/)
- [TypeScript Docs](https://www.typescriptlang.org/docs/)

---

**Last Updated**: 2024-12-29
**AI Assistant**: Claude Code
**Version**: 1.0
