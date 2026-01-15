# Spring AI Function Calling Implementation

> Status: This document predates the EM/SM/CM naming and live feed updates.
> Current naming uses EM/SM/CM with tool names like `getAllEMs`, `createEM`, and endpoints like `/api/timeline/ems`.
> For current details, see `docs/backend/AI_INTEGRATION.md`.

## Overview

This document explains how the Timeline Viewer uses Spring AI 1.1.2's function calling capabilities to enable the LLM to directly interact with timeline data through Java functions.

## What is Function Calling?

Function calling allows the LLM to invoke Java methods when it needs to:
- Query current system data
- Create new EMs, SMs, or CMs
- Update existing records
- Delete data
- Get real-time information (like current date/time)

Instead of loading all data into the context (which has token limits), the LLM can selectively call functions to retrieve only the data it needs.

## Architecture

### Component Flow

```
User Query → AIController → TimelineAIService → ChatModel + Tools → LLM
                                                       ↓
                                              LLM decides tool calls
                                                       ↓
                                              Spring AI invokes tools
                                                       ↓
                                              TimelineTools methods
                                                       ↓
                                              TimelineService → DB
                                                       ↓
                                              Results → LLM → Response
```

### Session-Based Chat History

The AI service maintains conversation history per session:

```
Frontend → POST /api/ai/chat { message, sessionId }
                    ↓
         TimelineAIService
         - chatSessions: Map<sessionId, ChatSession>
         - Builds: SystemMessage + History + UserMessage
         - Calls LLM with tool callbacks
         - Stores exchange in history
                    ↓
         Response: { response, sessionId }
```

**Session Features**:
- Max 20 messages per session (FIFO trimming)
- 30-minute TTL with automatic cleanup
- Sessions allow context-aware follow-up questions

## Implementation

### 1. Tool Definitions (TimelineTools.java)

```java
@Slf4j
@Component
@RequiredArgsConstructor
public class TimelineTools {

    private final TimelineService timelineService;

    @Tool(name = "getAllEMs", description = "Get all EMs in the timeline system")
    public List<E> getAllEMs() {
        log.info("Tool invoked: getAllEMs");
        List<E> result = timelineService.getAllEMs();
        log.info("getAllEMs returning {} EMs", result.size());
        return result;
    }

    @Tool(name = "getEMById", description = "Get a specific EM by its ID")
    public E getEMById(
        @ToolParam(required = true, description = "The ID of the EM to retrieve")
        Long id
    ) {
        log.info("Tool invoked: getEMById(id={})", id);
        return timelineService.getEMById(id)
            .orElseThrow(() -> new IllegalArgumentException("EM not found with ID: " + id));
    }

    // ... 22 more tools
}
```

**Key Features**:
- `@Tool` - Declares a tool with name and description
- `@ToolParam` - Documents each parameter for schema generation
- `@Slf4j` - All tools log invocation and results for debugging
- Methods call `TimelineService` directly

### 2. AI Service with Session History (TimelineAIService.java)

```java
@Service
public class TimelineAIService {
    private final Map<String, ChatSession> chatSessions = new ConcurrentHashMap<>();

    public ChatResult chat(String userMessage, String sessionId) {
        // Get or create session
        ChatSession session = chatSessions.computeIfAbsent(sessionId,
            id -> new ChatSession(id, new ArrayList<>(), Instant.now()));

        // Build messages: System + History + Current
        List<Message> messages = new ArrayList<>();
        messages.add(new SystemMessage(systemPrompt));
        messages.addAll(session.getMessages());  // Previous exchanges
        messages.add(new UserMessage(userMessage));

        // Call LLM with tools
        OpenAiChatOptions options = OpenAiChatOptions.builder()
            .model(model)
            .temperature(temperature)
            .toolCallbacks(toolCallbackProvider.getToolCallbacks())
            .build();

        ChatResponse chatResponse = chatModel.call(new Prompt(messages, options));
        String response = chatResponse.getResult().getOutput().getText();

        // Store exchange in history
        session.addMessage(new UserMessage(userMessage));
        session.addMessage(new AssistantMessage(response));
        session.trimHistory(MAX_HISTORY_MESSAGES);

        return new ChatResult(response, sessionId);
    }
}
```

---

## Available Tools (24 Total)

### System Tools

#### 1. getCurrentDateTime
**Description**: Get the current server date and time. Use this to know what the current date is.
**Parameters**: None
**Returns**: String with current date/time in ISO and human-readable format

**Example Chat Inputs**:
```
"What is the current date and time?"
"What's today's date?"
"Tell me the current time"
```

---

### Query Tools - EMs

#### 2. getAllEMs
**Description**: Get all EMs in the timeline system
**Parameters**: None
**Returns**: `List<E>`

**Example Chat Inputs**:
```
"Show me all EMs"
"List all EMs in the system"
"How many EMs are there?"
"What EMs exist?"
```

#### 3. getEMById
**Description**: Get a specific EM by its ID
**Parameters**:
- `id` (Long, required) - The EM ID
**Returns**: `E`

**Example Chat Inputs**:
```
"Show me EM with ID 1"
"Get EM 5"
"What is EM number 3?"
"Fetch the EM with id 2"
```

#### 4. getEMByName
**Description**: Find an EM by its name
**Parameters**:
- `name` (String, required) - The EM name
**Returns**: `E`

**Example Chat Inputs**:
```
"Find EM named E1"
"Get EM E3"
"Show me the EM called E5"
"Look up EM E2"
```

#### 5. countEMs
**Description**: Get the total count of EMs in the system
**Parameters**: None
**Returns**: `long`

**Example Chat Inputs**:
```
"How many EMs are there?"
"Count all EMs"
"What's the total number of EMs?"
"Give me the EM count"
```

---

### Query Tools - State Machines

#### 6. getStateMachineById
**Description**: Get a specific state machine by its ID
**Parameters**:
- `id` (Long, required) - The state machine ID
**Returns**: `SM`

**Example Chat Inputs**:
```
"Show me state machine 5"
"Get SM with ID 3"
"What is state machine number 7?"
"Fetch SM 10"
```

#### 7. getStateMachinesForEM
**Description**: Get all state machines for a specific EM
**Parameters**:
- `emId` (Long, required) - The EM ID
**Returns**: `List<SM>`

**Example Chat Inputs**:
```
"What state machines does E1 have?"
"Show SMs for EM 1"
"List all state machines belonging to E3"
"Get the SMs of EM 5"
```

#### 8. getAllStateMachines
**Description**: Get all state machines across all EMs
**Parameters**: None
**Returns**: `List<SM>`

**Example Chat Inputs**:
```
"Show me all state machines"
"List every SM in the system"
"Get all SMs"
"What state machines exist?"
```

#### 9. getActiveStateMachinesAt
**Description**: Get state machines active at a specific timestamp for an EM
**Parameters**:
- `emId` (Long, required) - The EM ID
- `timestamp` (String, required) - ISO-8601 timestamp
**Returns**: `List<SM>`

**Example Chat Inputs**:
```
"What SM was active for E1 at 2026-01-02T10:30:00Z?"
"Which state machine was running for EM 2 at 19:15?"
"Show active SMs for E3 at the current time"
"Find the SM that was active for E1 five minutes ago"
```

#### 10. countStateMachines
**Description**: Get the total count of state machines in the system
**Parameters**: None
**Returns**: `long`

**Example Chat Inputs**:
```
"How many state machines are there?"
"Count all SMs"
"What's the total number of state machines?"
"Give me the SM count"
```

---

### Query Tools - Concurrent Modes

#### 11. getConcurrentModeById
**Description**: Get a specific concurrent mode by its ID
**Parameters**:
- `id` (Long, required) - The concurrent mode ID
**Returns**: `CM`

**Example Chat Inputs**:
```
"Show me concurrent mode 5"
"Get CM with ID 3"
"What is concurrent mode number 7?"
"Fetch CM 10"
```

#### 12. getConcurrentModesForStateMachine
**Description**: Get all concurrent modes for a specific state machine
**Parameters**:
- `smId` (Long, required) - The SM ID
**Returns**: `List<CM>`

**Example Chat Inputs**:
```
"What concurrent modes does SM1 have?"
"Show CMs for state machine 5"
"List all concurrent modes in SM3"
"Get the CMs of state machine 10"
```

#### 13. getAllConcurrentModes
**Description**: Get all concurrent modes across all state machines
**Parameters**: None
**Returns**: `List<CM>`

**Example Chat Inputs**:
```
"Show me all concurrent modes"
"List every CM in the system"
"Get all CMs"
"What concurrent modes exist?"
```

#### 14. getActiveConcurrentModesAt
**Description**: Get concurrent modes active at a specific timestamp for a state machine
**Parameters**:
- `smId` (Long, required) - The state machine ID
- `timestamp` (String, required) - ISO-8601 timestamp
**Returns**: `List<CM>`

**Example Chat Inputs**:
```
"What CM was active for SM1 at 2026-01-02T10:30:00Z?"
"Which concurrent mode was running for state machine 5 at 19:15?"
"Show active CMs for SM3 at the current time"
"Find the CM that was active for SM1 five minutes ago"
```

#### 15. countConcurrentModes
**Description**: Get the total count of concurrent modes in the system
**Parameters**: None
**Returns**: `long`

**Example Chat Inputs**:
```
"How many concurrent modes are there?"
"Count all CMs"
"What's the total number of concurrent modes?"
"Give me the CM count"
```

---

### Create Tools

#### 16. createEM
**Description**: Create a new EM. Optionally specify time bounds.
**Parameters**:
- `name` (String, required) - The EM name
- `startTime` (String, optional) - ISO-8601 start time
- `endTime` (String, optional) - ISO-8601 end time
**Returns**: `E`
**Notes**: If SMs are added later, EM bounds auto-expand to cover them.

**Example Chat Inputs**:
```
"Create a new EM called E9"
"Add EM named TestEM"
"Make a new EM E10 starting at 2026-01-02T10:00:00Z"
"Create EM Production with start time 09:00 and end time 17:00"
```

#### 17. createStateMachine
**Description**: Create a new SM for an EM. SMs must be non-overlapping and contiguous.
**Parameters**:
- `emId` (Long, required) - The EM ID
- `name` (String, required) - The SM name
- `startTime` (String, required) - ISO-8601 start time
- `endTime` (String, required) - ISO-8601 end time
**Returns**: `SM`

**Example Chat Inputs**:
```
"Create SM for E1 from 2026-01-02T10:00:00Z to 2026-01-02T10:15:00Z"
"Add a state machine to EM 5 called SM_Test from 11:00 to 11:30"
"Make a new SM named Processing for E3 starting at 14:00 ending at 14:20"
"Create state machine for EM 2 from now until 30 minutes from now"
```

#### 18. createConcurrentMode
**Description**: Create a new CM within an SM. CMs must start at or after SM start time but may extend beyond SM end time.
**Parameters**:
- `smId` (Long, required) - The SM ID
- `name` (String, required) - The CM name
- `startTime` (String, required) - ISO-8601 start time
- `endTime` (String, required) - ISO-8601 end time
**Returns**: `CM`

**Example Chat Inputs**:
```
"Create CM for SM1 from 2026-01-02T10:01:00Z to 2026-01-02T10:05:00Z"
"Add a concurrent mode to state machine 5 called CM_Active from 11:05 to 11:25"
"Make a new CM named Running for SM3 starting at 14:02 ending at 14:18"
"Create concurrent mode for state machine 10 from 15:00 to 15:30"
```

---

### Update Tools

#### 19. updateEM
**Description**: Update an EM's name and/or time bounds. Time bounds must contain all SMs.
**Parameters**:
- `id` (Long, required) - The EM ID
- `name` (String, optional) - New name (null to keep current)
- `startTime` (String, optional) - New start time (null to keep current)
- `endTime` (String, optional) - New end time (null to keep current)
**Returns**: `E`

**Example Chat Inputs**:
```
"Rename EM 1 to ProductionLine"
"Update E3's name to TestEM"
"Change EM 5's end time to 2026-01-02T18:00:00Z"
"Update EM 2 with name 'MainProcess' and extend end time by 1 hour"
```

#### 20. updateStateMachine
**Description**: Update a state machine's name and/or time range.
**Parameters**:
- `id` (Long, required) - The SM ID
- `name` (String, optional) - New name (null to keep current)
- `startTime` (String, optional) - New start time (null to keep current)
- `endTime` (String, optional) - New end time (null to keep current)
**Returns**: `SM`

**Example Chat Inputs**:
```
"Rename SM 5 to ProcessingPhase"
"Update state machine 3's name to Initialization"
"Change SM 10's end time to 2026-01-02T15:30:00Z"
"Extend state machine 7's duration by 10 minutes"
```

#### 21. updateConcurrentMode
**Description**: Update a concurrent mode's name and/or time range.
**Parameters**:
- `id` (Long, required) - The CM ID
- `name` (String, optional) - New name (null to keep current)
- `startTime` (String, optional) - New start time (null to keep current)
- `endTime` (String, optional) - New end time (null to keep current)
**Returns**: `CM`

**Example Chat Inputs**:
```
"Rename CM 5 to ActiveMode"
"Update concurrent mode 3's name to Processing"
"Change CM 10's end time to 2026-01-02T15:25:00Z"
"Shorten concurrent mode 7 by 5 minutes"
```

---

### Delete Tools

#### 22. deleteEM
**Description**: Delete an EM and all its state machines and concurrent modes
**Parameters**:
- `id` (Long, required) - The EM ID
**Returns**: Success message

**Example Chat Inputs**:
```
"Delete EM 5"
"Remove EM E3"
"Delete the EM with ID 8"
"Destroy EM 2 and all its data"
```

#### 23. deleteStateMachine
**Description**: Delete a state machine and all its concurrent modes
**Parameters**:
- `id` (Long, required) - The SM ID
**Returns**: Success message

**Example Chat Inputs**:
```
"Delete state machine 10"
"Remove SM 5"
"Delete the state machine with ID 15"
"Destroy SM 7 and its CMs"
```

#### 24. deleteConcurrentMode
**Description**: Delete a concurrent mode
**Parameters**:
- `id` (Long, required) - The CM ID
**Returns**: Success message

**Example Chat Inputs**:
```
"Delete concurrent mode 20"
"Remove CM 15"
"Delete the concurrent mode with ID 25"
"Destroy CM 12"
```

---

## Example Conversations

### Simple Query Flow

**User**: "How many EMs are there?"

**LLM Actions**:
1. Calls `countEMs()` → Returns `8`

**Response**: "There are 8 EMs in the system."

---

### Follow-up Questions (Using Session History)

**User**: "Show me E1"

**LLM Actions**:
1. Calls `getEMByName("E1")` → Returns EM details

**Response**: "E1 (ID: 1) runs from 2026-01-02T10:00:00Z to 2026-01-02T10:45:00Z"

**User**: "What SMs does it have?"

**LLM Actions** (knows "it" = E1 from history):
1. Calls `getStateMachinesForEM(1)` → Returns 3 SMs

**Response**: "E1 has 3 state machines: SM1, SM2, and SM3..."

**User**: "Tell me about the first one"

**LLM Actions** (knows context from history):
1. Calls `getStateMachineById(1)` → Returns SM1 details
2. Calls `getConcurrentModesForStateMachine(1)` → Returns CMs

**Response**: "SM1 runs from 10:00 to 10:15 and contains 2 concurrent modes..."

---

### Multi-Step Creation

**User**: "Create a new EM E9 and add a state machine to it"

**LLM Actions**:
1. Calls `getCurrentDateTime()` → Gets current time as reference
2. Calls `createEM("E9")` → Returns E with id=9
3. Calls `createStateMachine(9, "SM1", startTime, endTime)` → Returns SM

**Response**: "I've created EM E9 with ID 9 and added SM1 to it running from..."

---

### Complex Query

**User**: "Which EM has the most state machines?"

**LLM Actions**:
1. Calls `getAllEMs()` → Returns all EMs
2. For each EM, calls `getStateMachinesForEM(emId)` → Counts SMs

**Response**: "E3 has the most state machines with 5 SMs, followed by E1 with 3 SMs..."

---

### Time-Based Query

**User**: "What was happening for E1 at 10:30?"

**LLM Actions**:
1. Calls `getActiveStateMachinesAt(1, "2026-01-02T10:30:00Z")` → Returns active SM
2. Calls `getActiveConcurrentModesAt(smId, "2026-01-02T10:30:00Z")` → Returns active CM

**Response**: "At 10:30, E1 was in SM2 (running 10:15-10:30) with CM1 active..."

---

### Update and Verify

**User**: "Rename E1 to MainProduction"

**LLM Actions**:
1. Calls `getEMByName("E1")` → Gets EM ID
2. Calls `updateEM(1, "MainProduction", null, null)` → Updates name

**Response**: "EM E1 has been renamed to MainProduction."

**User**: "Show me its current state"

**LLM Actions**:
1. Calls `getEMById(1)` → Returns updated EM

**Response**: "MainProduction (ID: 1) runs from..."

---

## OpenRouter Compatibility

**Supported Models**:
- `openai/gpt-4-turbo` - Best function calling support
- `openai/gpt-3.5-turbo` - Good support, cheaper
- `anthropic/claude-3-sonnet` - Excellent support

**Limited Support**:
- `mistralai/devstral-2512:free` - May not support function calling well

---

## Troubleshooting

### Functions Not Being Called

**Symptom**: LLM doesn't use functions, provides generic answers

**Solutions**:
1. Use a function-calling compatible model (GPT-4-turbo recommended)
2. Check tool registrations in logs
3. Verify `@Tool` annotations are present

### Timestamp Issues

**Symptom**: LLM changes 2026 to 2025 in responses

**Solutions**:
1. Use `getCurrentDateTime` tool to verify current date
2. Temperature is set to 0.2 for factual responses
3. System prompt explicitly states 2026 is correct

### Session Not Maintained

**Symptom**: LLM forgets previous messages

**Solutions**:
1. Check that sessionId is being passed from frontend
2. Verify session hasn't expired (30-minute TTL)
3. Check server logs for session creation/cleanup

---

## Logging

All tools log their invocation and results:

```
INFO  c.k.t.ai.TimelineTools - Tool invoked: getAllEMs
INFO  c.k.t.ai.TimelineTools - getAllEMs returning 8 EMs
INFO  c.k.t.ai.TimelineTools - Tool invoked: getStateMachinesForEM(emId=1)
INFO  c.k.t.ai.TimelineTools - getStateMachinesForEM returning 3 SMs
```

Enable DEBUG logging for more detail:

```yaml
logging:
  level:
    org.springframework.ai: DEBUG
    com.kk.timeline.ai: DEBUG
```

