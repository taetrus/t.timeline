# MCP (Model Context Protocol) Integration

This document provides comprehensive documentation for the MCP server integration in the Timeline Viewer application. The system exposes timeline functionality to AI models via the standard Model Context Protocol with SSE transport.

## Table of Contents

1. [What is MCP?](#what-is-mcp)
2. [Architecture Overview](#architecture-overview)
3. [Spring AI MCP Server](#spring-ai-mcp-server)
4. [Tool Calling System](#tool-calling-system)
5. [MCP Resources](#mcp-resources)
6. [MCP Prompts](#mcp-prompts)
7. [Session Management](#session-management)
8. [OpenRouter Integration](#openrouter-integration)
9. [PlantUML Diagrams](#plantuml-diagrams)
10. [API Reference](#api-reference)

---

## What is MCP?

**Model Context Protocol (MCP)** is a standard for AI models to interact with external data sources and tools. It provides a structured way to:

- **Tools**: Functions the AI can call to perform actions
- **Resources**: Read-only data endpoints the AI can query
- **Prompts**: Pre-defined prompt templates with parameters

### Why MCP?

| Benefit | Description |
|---------|-------------|
| **Standardization** | Common protocol across AI providers |
| **Discovery** | AI can query available capabilities |
| **Type Safety** | Structured schemas for parameters/returns |
| **Bidirectional** | Server can notify clients of changes |

---

## Architecture Overview

### High-Level MCP Architecture

```
┌─────────────────────────────────────────────────────────────────────────────┐
│                         TIMELINE MCP SERVER                                 │
│                                                                             │
│  ┌───────────────────────────────────────────────────────────────────────┐ │
│  │                    MCP Server (Spring AI Boot Starter)                │ │
│  │  ┌─────────────┐  ┌─────────────┐  ┌─────────────────────────────┐   │ │
│  │  │   Tools     │  │  Resources  │  │         Prompts             │   │ │
│  │  │   (37)      │  │    (12)     │  │          (8)                │   │ │
│  │  └──────┬──────┘  └──────┬──────┘  └─────────────┬───────────────┘   │ │
│  │         │                │                       │                    │ │
│  │  ┌──────▼──────────────────────────────────────────────────────┐     │ │
│  │  │           MethodToolCallbackProvider                        │     │ │
│  │  │  (Auto-discovers @Tool annotations)                         │     │ │
│  │  └─────────────────────────────────────────────────────────────┘     │ │
│  └───────────────────────────────────────────────────────────────────────┘ │
│                                    │                                       │
│  ┌─────────────────┐    ┌─────────▼─────────┐    ┌───────────────────┐    │
│  │ TimelineTools   │    │ TimelineService   │    │ AI Configuration  │    │
│  │ (30 tools)      │───►│ (Business Logic)  │    │ (OpenRouter/LM)   │    │
│  ├─────────────────┤    └─────────┬─────────┘    └───────────────────┘    │
│  │TimelineConfig   │              │                                        │
│  │ Tools (7 tools) │              ▼                                        │
│  └─────────────────┘    ┌───────────────────┐                              │
│                         │ Repository Layer  │                              │
│                         │ (JPA + H2)        │                              │
│                         └───────────────────┘                              │
└─────────────────────────────────────────────────────────────────────────────┘
                                    │
                                    │ SSE Transport
                                    ▼
┌─────────────────────────────────────────────────────────────────────────────┐
│                            MCP CLIENTS                                      │
│                                                                             │
│  ┌──────────────────┐   ┌────────────────┐   ┌─────────────────────────┐   │
│  │  Chat Interface  │   │  External MCP  │   │   Claude/GPT/etc.       │   │
│  │  (React Frontend)│   │    Clients     │   │   (via OpenRouter)      │   │
│  └──────────────────┘   └────────────────┘   └─────────────────────────┘   │
└─────────────────────────────────────────────────────────────────────────────┘
```

### Dual Interface Model

The application exposes timeline functionality through **two parallel interfaces**:

1. **REST API (`/api/ai/chat`)**: Traditional chat endpoint with session management
2. **MCP Server (`/sse`, `/mcp/message`)**: Standard MCP protocol endpoints

```
┌─────────────────────────┐     ┌─────────────────────────┐
│    REST Chat API        │     │    MCP Server           │
│                         │     │                         │
│  POST /api/ai/chat      │     │  GET /sse               │
│  DELETE /api/ai/...     │     │  POST /mcp/message      │
│                         │     │                         │
│  Session-based history  │     │  Stateless protocol     │
│  Config parsing         │     │  Standard discovery     │
└──────────┬──────────────┘     └──────────┬──────────────┘
           │                               │
           └───────────┬───────────────────┘
                       │
                       ▼
            ┌─────────────────────┐
            │  Same Tool Layer    │
            │  (TimelineTools +   │
            │  TimelineConfigTools)│
            └──────────┬──────────┘
                       │
                       ▼
            ┌─────────────────────┐
            │  TimelineService    │
            │  (Business Logic)   │
            └─────────────────────┘
```

---

## Spring AI MCP Server

### Configuration

```yaml
# application.yml
spring:
  ai:
    mcp:
      server:
        enabled: true
        name: timeline-mcp-server
        version: 1.0.0
        type: SYNC
        instructions: "Timeline MCP Server - provides tools for managing hierarchical time-bound intervals"
        tool-change-notification: true
        resource-change-notification: true
        prompt-change-notification: true
        sse-message-endpoint: /mcp/message
```

### Auto-Discovery Mechanism

Spring AI MCP Server auto-discovers beans:

| Bean Type | Registration |
|-----------|--------------|
| `ToolCallbackProvider` | Registered as MCP tools |
| `SyncResourceSpecification` | Registered as MCP resources |
| `SyncPromptSpecification` | Registered as MCP prompts |

### Tool Registration Flow

```java
// McpServerConfiguration.java
@Bean
@Primary
public ToolCallbackProvider timelineToolCallbackProvider() {
    ToolCallbackProvider provider = MethodToolCallbackProvider.builder()
        .toolObjects(timelineTools, timelineConfigTools)
        .build();

    // Logs all registered tools
    ToolCallback[] callbacks = provider.getToolCallbacks();
    for (ToolCallback callback : callbacks) {
        log.debug("  - {}: {}",
            callback.getToolDefinition().name(),
            callback.getToolDefinition().description());
    }
    return provider;
}
```

---

## Tool Calling System

### Tool Definition Pattern

Tools are defined using `@Tool` and `@ToolParam` annotations:

```java
@Tool(
    name = "getEMByName",
    description = "Find an EM by its name. Use this when the user says something like 'EM1', 'EM5' etc."
)
public EMDTO getEMByName(
    @ToolParam(required = true, description = "The name of the EM (e.g., 'EM1')")
    String name
) {
    log.info("Tool invoked: getEMByName(name={})", name);
    EM em = timelineService.getEMByName(name)
        .orElseThrow(() -> new IllegalArgumentException("EM not found: " + name));
    return EMDTO.from(em);
}
```

### Complete Tool Inventory (37 Tools)

#### System Tools (1)
| Tool | Description |
|------|-------------|
| `getCurrentDateTime` | Get current server date/time |

#### EM Query Tools (4)
| Tool | Description |
|------|-------------|
| `getAllEMs` | Get all EMs with nested SMs and CMs |
| `getEMById` | Get EM by database ID |
| `getEMByName` | Get EM by name (PREFERRED) |
| `countEMs` | Count total EMs |

#### SM Query Tools (7)
| Tool | Description |
|------|-------------|
| `getSMById` | Get SM by database ID |
| `getSMByName` | Get SM by name (PREFERRED) |
| `getSMsForEM` | Get SMs for EM by EM ID |
| `getSMsForEMByName` | Get SMs for EM by name (PREFERRED) |
| `getAllSMs` | Get all SMs across all EMs |
| `getActiveSMsAt` | Get SMs active at specific timestamp |
| `countSMs` | Count total SMs |

#### CM Query Tools (7)
| Tool | Description |
|------|-------------|
| `getCMById` | Get CM by database ID |
| `getCMByName` | Get CM by name (PREFERRED) |
| `getCMsForSM` | Get CMs for SM by SM ID |
| `getCMsForSMByName` | Get CMs for SM by name (PREFERRED) |
| `getAllCMs` | Get all CMs |
| `getActiveCMsAt` | Get CMs active at specific timestamp |
| `countCMs` | Count total CMs |

#### CRUD Operations (9)
| Tool | Description |
|------|-------------|
| `createEM` | Create new EM |
| `createSM` | Create SM (validates non-overlap) |
| `createCM` | Create CM (validates constraints) |
| `updateEM` | Update EM name/bounds |
| `updateSM` | Update SM name/time |
| `updateCM` | Update CM name/time |
| `deleteEM` | Delete EM and all children |
| `deleteSM` | Delete SM and all children |
| `deleteCM` | Delete CM |

#### Utility Tools (2)
| Tool | Description |
|------|-------------|
| `getTimelineStats` | Get EM/SM/CM counts |
| `getServerInfo` | Server metadata |

#### Configuration Tools (7)
| Tool | Description |
|------|-------------|
| `configureTimelineDisplay` | Set colors, labels, tick mode |
| `filterTimelineByEntities` | Filter by EM IDs/names |
| `filterTimelineByTimeRange` | Filter by time range |
| `highlightTimelineElements` | Highlight specific elements |
| `zoomTimeline` | Set zoom level/center |
| `resetTimelineConfig` | Reset to defaults |
| `getTimelineConfig` | Get current config |

### Tool Invocation Flow

```
User Query: "Show me all SMs in EM1"
           │
           ▼
┌─────────────────────────────────────┐
│        AI Model (LLM)               │
│  Analyzes: "User wants SMs in EM1"   │
│  Decides: Use getSMsForEMByName     │
│  Generates: tool call JSON          │
└───────────────┬─────────────────────┘
                │
                ▼ JSON-RPC
┌─────────────────────────────────────┐
│     Spring AI Tool Resolution       │
│  1. Find tool by name               │
│  2. Marshal parameters              │
│  3. Invoke Java method              │
└───────────────┬─────────────────────┘
                │
                ▼
┌─────────────────────────────────────┐
│  TimelineTools.getSMsForEMByName()  │
│  → timelineService.getEMByName("EM1")│
│  → timelineService.getSMsForEM(emId)│
│  → Convert to DTOs                  │
└───────────────┬─────────────────────┘
                │
                ▼
┌─────────────────────────────────────┐
│        AI Model (LLM)               │
│  Receives: [SM1, SM2, SM3] data     │
│  Generates: Human-readable response │
└─────────────────────────────────────┘
                │
                ▼
Response: "EM1 has 3 SMs: SM1 (10:00-10:10), SM2 (10:10-10:20)..."
```

---

## MCP Resources

Resources are read-only data endpoints that AI can query directly.

### Resource Registration

```java
// TimelineMcpResources.java
@Bean
public List<SyncResourceSpecification> mcpResourceSpecifications() {
    return List.of(
        SyncResourceSpecification.builder()
            .uri("timeline://ems")
            .name("All EMs")
            .description("Get all EMs in the system")
            .mimeType("application/json")
            .readHandler((exchange, request) -> {
                List<EM> ems = timelineService.getAllEMs();
                return new ReadResourceResult(
                    List.of(new TextResourceContents(
                        request.uri(),
                        "application/json",
                        objectMapper.writeValueAsString(ems)
                    ))
                );
            })
            .build()
    );
}
```

### Available Resources (12)

| URI | Description |
|-----|-------------|
| `timeline://ems` | All EMs |
| `timeline://sms` | All SMs |
| `timeline://cms` | All CMs |
| `timeline://stats` | Timeline statistics |
| `timeline://em/id/{id}` | EM by ID |
| `timeline://em/name/{name}` | EM by name |
| `timeline://sm/id/{id}` | SM by ID |
| `timeline://sm/name/{name}` | SM by name |
| `timeline://cm/id/{id}` | CM by ID |
| `timeline://cm/name/{name}` | CM by name |
| `timeline://em/{emId}/sms` | SMs for EM |
| `timeline://sm/{smId}/cms` | CMs for SM |

---

## MCP Prompts

Pre-defined prompt templates with parameters for common operations.

### Prompt Registration

```java
// TimelineMcpPrompts.java
@Bean
public List<SyncPromptSpecification> mcpPromptSpecifications() {
    return List.of(
        SyncPromptSpecification.builder()
            .name("analyze-em")
            .description("Analyze a specific EM in detail")
            .arguments(List.of(
                new PromptArgument("emName", "The EM name to analyze", true)
            ))
            .promptHandler((exchange, request) -> {
                String emName = request.arguments().get("emName");
                return new GetPromptResult(
                    "Analyze EM: " + emName,
                    List.of(new PromptMessage(
                        Role.USER,
                        new TextContent("Analyze " + emName + " showing SMs, CMs, durations...")
                    ))
                );
            })
            .build()
    );
}
```

### Available Prompts (8)

| Prompt Name | Description | Parameters |
|-------------|-------------|------------|
| `timeline-system-prompt` | Full system context | None |
| `analyze-em` | Analyze specific EM | `emName` |
| `find-time-gaps` | Find timeline gaps | `emName` (optional) |
| `create-timeline` | Create new structure | `emName`, `numSMs` |
| `compare-ems` | Compare two EMs | `em1Name`, `em2Name` |
| `timeline-summary` | System summary | None |
| `active-at-time` | Elements at timestamp | `timestamp` |
| `configure-visualization` | Visualization config | `config` (JSON) |

---

## Session Management

The REST API (`/api/ai/chat`) maintains conversation history per session.

### Session Architecture

```
┌────────────────────────────────────────────────────────────────┐
│                    TimelineAIService                           │
│                                                                │
│  chatSessions: ConcurrentHashMap<String, ChatSession>          │
│                                                                │
│  ┌─────────────────────────────────────────────────────────┐   │
│  │ ChatSession                                             │   │
│  │  - id: String (UUID)                                    │   │
│  │  - messages: List<Message> (max 20)                     │   │
│  │  - lastAccess: Instant (for TTL)                        │   │
│  └─────────────────────────────────────────────────────────┘   │
│                                                                │
│  Session Cleanup Task (every 5 minutes)                        │
│  - Remove sessions with lastAccess > 30 minutes                │
└────────────────────────────────────────────────────────────────┘
```

### Session Flow

```java
public ChatResult chat(String userMessage, String sessionId) {
    // 1. Get or create session
    if (sessionId == null) {
        sessionId = UUID.randomUUID().toString();
    }
    ChatSession session = chatSessions.computeIfAbsent(sessionId,
        id -> new ChatSession(id, new ArrayList<>(), Instant.now()));

    // 2. Update last access
    session.updateLastAccess();

    // 3. Build message list
    List<Message> messages = new ArrayList<>();
    messages.add(new SystemMessage(systemPrompt));
    messages.addAll(session.getMessages());  // History
    messages.add(new UserMessage(userMessage));  // Current

    // 4. Call LLM with tools
    OpenAiChatOptions options = OpenAiChatOptions.builder()
        .model(currentModel)
        .temperature(temperature)
        .toolCallbacks(toolCallbackProvider.getToolCallbacks())
        .build();

    ChatResponse response = chatModel.call(new Prompt(messages, options));

    // 5. Store in history
    session.addMessage(new UserMessage(userMessage));
    session.addMessage(new AssistantMessage(response.getResult().getOutput().getContent()));

    // 6. Trim to max 20 messages
    session.trimHistory(20);

    return new ChatResult(response.getResult().getOutput().getContent(), sessionId);
}
```

### Session Configuration

| Parameter | Value | Description |
|-----------|-------|-------------|
| Max messages | 20 | FIFO trimming |
| TTL | 30 minutes | Inactive session cleanup |
| Cleanup interval | 5 minutes | Scheduled task frequency |
| Storage | In-memory | ConcurrentHashMap |

---

## OpenRouter Integration

### Challenge

OpenRouter requires custom HTTP headers (`HTTP-Referer`, `X-Title`) that standard OpenAI clients don't provide.

### Solution: RestClientCustomizer

```java
// ChatClientConfiguration.java
@Bean
@ConditionalOnProperty(name = "app.openrouter.enabled", havingValue = "true")
public RestClientCustomizer openRouterHeaders(OpenRouterHeadersProperties properties) {
    return restClientBuilder -> {
        if (StringUtils.hasText(properties.referer())) {
            restClientBuilder.defaultHeader("HTTP-Referer", properties.referer());
        }
        if (StringUtils.hasText(properties.title())) {
            restClientBuilder.defaultHeader("X-Title", properties.title());
        }
    };
}
```

### Why This Works

1. Spring Boot auto-applies `RestClientCustomizer` beans to ALL RestClient instances
2. Spring AI internally uses RestClient for OpenAI API calls
3. Headers are transparently added to every request
4. Conditional activation via `app.openrouter.enabled`

### Dual Provider Configuration

```yaml
# application-openrouter.yml (Cloud)
spring:
  ai:
    openai:
      api-key: ${OPENAI_API_KEY}
      base-url: https://openrouter.ai/api
      chat:
        options:
          model: openrouter/free
          temperature: 0.3

app:
  openrouter:
    enabled: true
    referer: https://github.com/timeline-viewer
    title: Timeline Viewer
```

```yaml
# application-lmstudio.yml (Local)
spring:
  ai:
    openai:
      base-url: http://localhost:1234/v1
      chat:
        options:
          model: local-model

app:
  openrouter:
    enabled: false  # Disables header injection
```

---

## PlantUML Diagrams

### Sequence Diagram: Complete Chat Flow with Tool Calling

```plantuml
@startuml mcp_chat_flow
!theme plain

title AI Chat Flow with Tool Calling

actor User
participant "React Frontend" as Frontend
participant "AIController" as Controller
participant "TimelineAIService" as AIService
participant "ChatModel\n(Spring AI)" as ChatModel
participant "OpenRouter API" as OpenRouter
participant "ToolCallbackProvider" as Tools
participant "TimelineTools" as TimelineTools
participant "TimelineService" as Service
database "H2 Database" as DB

== Initial Request ==
User -> Frontend: "Show me all SMs in EM1"
Frontend -> Controller: POST /api/ai/chat\n{message, sessionId}
Controller -> AIService: chat(message, sessionId)

== Session Management ==
AIService -> AIService: getOrCreateSession(sessionId)
AIService -> AIService: loadHistory()
AIService -> AIService: buildPrompt(\n  SystemMessage + History + UserMessage)

== LLM Request ==
AIService -> ChatModel: call(prompt, options)
note right: options includes\ntoolCallbacks from provider
ChatModel -> OpenRouter: POST /chat/completions
note right: Headers added:\nHTTP-Referer, X-Title

== Tool Selection ==
OpenRouter -> OpenRouter: Analyze query
OpenRouter -> OpenRouter: Select tool:\ngetSMsForEMByName
OpenRouter --> ChatModel: Tool call request:\n{name: "getSMsForEMByName",\n args: {emName: "EM1"}}

== Tool Execution ==
ChatModel -> Tools: resolveToolCallback("getSMsForEMByName")
Tools -> TimelineTools: invoke(emName="EM1")
TimelineTools -> Service: getEMByName("EM1")
Service -> DB: SELECT * FROM ems WHERE name='EM1'
DB --> Service: EM entity
Service --> TimelineTools: EM
TimelineTools -> Service: getSMsForEM(emId)
Service -> DB: SELECT * FROM sms WHERE em_id=?
DB --> Service: List<SM>
Service --> TimelineTools: List<SM>
TimelineTools --> Tools: List<SMDTO>
Tools --> ChatModel: Tool result

== Response Generation ==
ChatModel -> OpenRouter: Continue with tool result
OpenRouter -> OpenRouter: Generate response
OpenRouter --> ChatModel: "EM1 has 3 SMs:\nSM1 (10:00-10:10)..."
ChatModel --> AIService: ChatResponse

== Session Update ==
AIService -> AIService: storeInHistory(userMsg, assistantMsg)
AIService -> AIService: trimHistory(max=20)
AIService -> AIService: parseConfig(response)

== Response ==
AIService --> Controller: ChatResult(response, sessionId, config)
Controller --> Frontend: JSON response
Frontend --> User: Display formatted response

@enduml
```

### Sequence Diagram: MCP Protocol Flow

```plantuml
@startuml mcp_protocol_flow
!theme plain

title MCP Protocol Flow (SSE Transport)

participant "MCP Client" as Client
participant "SSE Endpoint\n(/sse)" as SSE
participant "Message Endpoint\n(/mcp/message)" as Message
participant "MCP Server\n(Spring AI)" as Server
participant "ToolCallbackProvider" as Tools
participant "ResourceSpecifications" as Resources
participant "PromptSpecifications" as Prompts

== Connection Establishment ==
Client -> SSE: GET /sse
SSE --> Client: SSE connection established
note right: Keep-alive connection\nfor server notifications

== Tool Discovery ==
Client -> Message: POST /mcp/message\n{method: "tools/list"}
Message -> Server: handleToolsList()
Server -> Tools: getToolCallbacks()
Tools --> Server: 37 tool definitions
Server --> Message: {tools: [...]}
Message --> Client: Tool list response

== Resource Discovery ==
Client -> Message: POST /mcp/message\n{method: "resources/list"}
Message -> Server: handleResourcesList()
Server -> Resources: getResources()
Resources --> Server: 12 resource definitions
Server --> Message: {resources: [...]}
Message --> Client: Resource list response

== Prompt Discovery ==
Client -> Message: POST /mcp/message\n{method: "prompts/list"}
Message -> Server: handlePromptsList()
Server -> Prompts: getPrompts()
Prompts --> Server: 8 prompt definitions
Server --> Message: {prompts: [...]}
Message --> Client: Prompt list response

== Tool Invocation ==
Client -> Message: POST /mcp/message\n{method: "tools/call",\n name: "getEMByName",\n arguments: {name: "EM1"}}
Message -> Server: handleToolCall()
Server -> Tools: invokeCallback("getEMByName", {name: "EM1"})
Tools --> Server: EM data
Server --> Message: {result: {id: 1, name: "EM1", ...}}
Message --> Client: Tool result

== Resource Read ==
Client -> Message: POST /mcp/message\n{method: "resources/read",\n uri: "timeline://ems"}
Message -> Server: handleResourceRead()
Server -> Resources: readResource("timeline://ems")
Resources --> Server: List<EM>
Server --> Message: {contents: [...]}
Message --> Client: Resource contents

== Prompt Get ==
Client -> Message: POST /mcp/message\n{method: "prompts/get",\n name: "analyze-em",\n arguments: {emName: "EM1"}}
Message -> Server: handlePromptGet()
Server -> Prompts: getPrompt("analyze-em", args)
Prompts --> Server: Prompt messages
Server --> Message: {messages: [...]}
Message --> Client: Prompt response

== Server Notifications ==
Server --> SSE: toolsChanged notification
SSE --> Client: event: toolsChanged
note right: Client can refresh\ntool list

@enduml
```

### Component Diagram: MCP Integration Architecture

```plantuml
@startuml mcp_components
!theme plain

title MCP Integration Components

package "MCP Server Layer" {
    component [MCP Server\n(Spring AI Boot Starter)] as MCPServer
    component [WebMvcSseServerTransportProvider] as Transport

    interface "/sse" as SSEEndpoint
    interface "/mcp/message" as MessageEndpoint

    Transport -up- SSEEndpoint
    Transport -up- MessageEndpoint
    MCPServer --> Transport
}

package "Tool Layer" {
    component [ToolCallbackProvider\n(Primary Bean)] as Provider
    component [TimelineTools\n(30 tools)] as TTools
    component [TimelineConfigTools\n(7 tools)] as CTools

    Provider --> TTools : scans @Tool
    Provider --> CTools : scans @Tool
}

package "Resource Layer" {
    component [SyncResourceSpecification\n(12 resources)] as Resources
    component [TimelineMcpResources] as ResourceDefs
    Resources --> ResourceDefs
}

package "Prompt Layer" {
    component [SyncPromptSpecification\n(8 prompts)] as Prompts
    component [TimelineMcpPrompts] as PromptDefs
    Prompts --> PromptDefs
}

package "Business Layer" {
    component [TimelineService] as Service
    component [Repositories] as Repos
    database "H2" as DB
}

package "AI Service Layer" {
    component [TimelineAIService] as AIService
    component [ChatModel\n(Spring AI)] as ChatModel
    component [Session Store] as Sessions
}

package "Configuration" {
    component [McpServerConfiguration] as Config
    component [ChatClientConfiguration] as ChatConfig
    component [RestClientCustomizer\n(OpenRouter Headers)] as Headers
}

MCPServer --> Provider : auto-discovers
MCPServer --> Resources : auto-discovers
MCPServer --> Prompts : auto-discovers

TTools --> Service
CTools --> Service
ResourceDefs --> Service
PromptDefs --> Service
Service --> Repos
Repos --> DB

AIService --> ChatModel
AIService --> Provider
AIService --> Sessions
ChatModel --> Headers : applies customizer

Config --> Provider : creates bean
ChatConfig --> Headers : creates bean

@enduml
```

### Activity Diagram: Tool Resolution and Execution

```plantuml
@startuml tool_resolution
!theme plain

title Tool Resolution and Execution

start

:Receive tool call request;
note right: {name: "getSMsForEMByName", arguments: {emName: "EM1"}}

:Extract tool name;
:toolName = "getSMsForEMByName";

:Search ToolCallbackProvider;

if (Tool found?) then (yes)
    :Get ToolCallback;
    :Extract method signature;

    :Marshal arguments;
    note right
        Match JSON arguments
        to Java parameters
    end note

    if (All required params present?) then (yes)
        :Invoke Java method;
        :TimelineTools.getSMsForEMByName("EM1");

        if (Method succeeds?) then (yes)
            :Convert result to JSON;
            :Return tool result;
            stop
        else (no)
            :Catch exception;
            :Return error result;
            note right: "EM not found: EM1"
            stop
        endif
    else (no)
        :Return parameter error;
        stop
    endif
else (no)
    :Return tool not found error;
    stop
endif

@enduml
```

### State Diagram: Chat Session Lifecycle

```plantuml
@startuml session_lifecycle
!theme plain

title Chat Session Lifecycle

[*] --> NoSession : First request\n(no sessionId)

NoSession --> Active : Create session\n(UUID generated)

Active : Session exists in map
Active : lastAccess updated on each request
Active : messages list grows (max 20)

Active --> Active : chat(message, sessionId)
note right: Update lastAccess\nAdd messages\nTrim if > 20

Active --> Expired : lastAccess > 30 min
note right: Cleanup task runs\nevery 5 minutes

Expired --> [*] : Remove from map

Active --> Cleared : DELETE /api/ai/chat/session/{id}
Cleared --> [*] : Remove from map

Active --> NoSession : New request\n(no sessionId)
note right: Start fresh session

@enduml
```

### Class Diagram: Core MCP Classes

```plantuml
@startuml mcp_classes
!theme plain

title Core MCP Classes

package "AI Service" {
    class TimelineAIService {
        - chatSessions: Map<String, ChatSession>
        - chatModel: ChatModel
        - toolCallbackProvider: ToolCallbackProvider
        - systemPrompt: String
        - temperature: double
        - maxTokens: int
        + chat(message, sessionId): ChatResult
        + clearSession(sessionId): void
        - parseConfigFromResponse(): ParsedResponse  (fallback; strips the block)
        - cleanupExpiredSessions(): void
    }

    class ChatSession {
        - id: String
        - messages: List<Message>
        - lastAccess: Instant
        + addMessage(message): void
        + trimHistory(max): void
        + updateLastAccess(): void
    }

    class ChatResult {
        + response: String
        + sessionId: String
        + config: TimelineConfigDTO
    }

    TimelineAIService --> ChatSession
    TimelineAIService --> ChatResult
}

package "Tools" {
    class TimelineTools {
        - timelineService: TimelineService
        + getAllEMs(): List<EMDTO>
        + getEMByName(name): EMDTO
        + getSMsForEMByName(emName): List<SMDTO>
        + createEM(name): EMDTO
        ..other tools..
    }

    class TimelineConfigTools {
        + configureTimelineDisplay(...): TimelineConfigDTO
        + filterTimelineByEntities(...): TimelineConfigDTO
        + highlightTimelineElements(...): TimelineConfigDTO
        ..other tools..
    }
}

package "MCP Resources" {
    class TimelineMcpResources {
        - timelineService: TimelineService
        + mcpResourceSpecifications(): List<SyncResourceSpecification>
    }

    class SyncResourceSpecification <<record>> {
        + uri: String
        + name: String
        + description: String
        + mimeType: String
        + readHandler: BiFunction
    }

    TimelineMcpResources --> SyncResourceSpecification
}

package "MCP Prompts" {
    class TimelineMcpPrompts {
        + mcpPromptSpecifications(): List<SyncPromptSpecification>
    }

    class SyncPromptSpecification <<record>> {
        + name: String
        + description: String
        + arguments: List<PromptArgument>
        + promptHandler: BiFunction
    }

    TimelineMcpPrompts --> SyncPromptSpecification
}

package "Configuration" {
    class McpServerConfiguration {
        + timelineToolCallbackProvider(): ToolCallbackProvider
    }

    class ChatClientConfiguration {
        + openRouterHeaders(): RestClientCustomizer
    }

    class MethodToolCallbackProvider {
        + builder(): Builder
        + getToolCallbacks(): ToolCallback[]
    }

    McpServerConfiguration --> MethodToolCallbackProvider
    McpServerConfiguration --> TimelineTools
    McpServerConfiguration --> TimelineConfigTools
}

@enduml
```

---

## API Reference

### REST Chat Endpoints

| Method | Endpoint | Description |
|--------|----------|-------------|
| `POST` | `/api/ai/chat` | Send chat message |
| `DELETE` | `/api/ai/chat/session/{id}` | Clear session |

**Chat Request:**
```json
{
    "message": "Show me all SMs in EM1",
    "sessionId": "abc-123"  // Optional
}
```

**Chat Response:**
```json
{
    "response": "EM1 has 3 SMs: SM1 (10:00-10:10)...",
    "sessionId": "abc-123",
    "config": null  // Or TimelineConfigDTO if LLM generated config
}
```

### MCP Protocol Endpoints

| Method | Endpoint | Description |
|--------|----------|-------------|
| `GET` | `/sse` | SSE connection for notifications |
| `POST` | `/mcp/message` | JSON-RPC message handler |

### MCP Message Examples

**List Tools:**
```json
// Request
{
    "jsonrpc": "2.0",
    "method": "tools/list",
    "id": 1
}

// Response
{
    "jsonrpc": "2.0",
    "result": {
        "tools": [
            {
                "name": "getEMByName",
                "description": "Find an EM by its name...",
                "inputSchema": {
                    "type": "object",
                    "properties": {
                        "name": {"type": "string", "description": "The EM name"}
                    },
                    "required": ["name"]
                }
            }
        ]
    },
    "id": 1
}
```

**Call Tool:**
```json
// Request
{
    "jsonrpc": "2.0",
    "method": "tools/call",
    "params": {
        "name": "getEMByName",
        "arguments": {"name": "EM1"}
    },
    "id": 2
}

// Response
{
    "jsonrpc": "2.0",
    "result": {
        "content": [
            {
                "type": "text",
                "text": "{\"id\":1,\"name\":\"EM1\",\"startTime\":\"2026-01-27T10:00:00Z\"...}"
            }
        ]
    },
    "id": 2
}
```

**Read Resource:**
```json
// Request
{
    "jsonrpc": "2.0",
    "method": "resources/read",
    "params": {
        "uri": "timeline://ems"
    },
    "id": 3
}

// Response
{
    "jsonrpc": "2.0",
    "result": {
        "contents": [
            {
                "uri": "timeline://ems",
                "mimeType": "application/json",
                "text": "[{\"id\":1,\"name\":\"EM1\"...}]"
            }
        ]
    },
    "id": 3
}
```

---

## Key Implementation Files

| File | Purpose |
|------|---------|
| `src/main/java/com/kk/timeline/ai/TimelineAIService.java` | Session-based chat service |
| `src/main/java/com/kk/timeline/ai/TimelineTools.java` | 30 timeline tools |
| `src/main/java/com/kk/timeline/ai/TimelineConfigTools.java` | 7 config tools |
| `src/main/java/com/kk/timeline/mcp/TimelineMcpResources.java` | 12 MCP resources |
| `src/main/java/com/kk/timeline/mcp/TimelineMcpPrompts.java` | 8 MCP prompts |
| `src/main/java/com/kk/timeline/mcp/McpServerConfiguration.java` | Tool registration |
| `src/main/java/com/kk/timeline/config/ChatClientConfiguration.java` | OpenRouter headers |
| `src/main/resources/application.yml` | MCP server config |

---

## Troubleshooting

| Issue | Cause | Solution |
|-------|-------|----------|
| HTTP 405 from OpenRouter | Missing headers | Check `app.openrouter.enabled=true` |
| Tools not discovered | Missing @Tool annotation | Verify annotation on methods |
| Session lost | TTL expired | Increase `sessionTtlMinutes` |
| Slow responses | High temperature | Lower to 0.2-0.3 |
| Tool not found | Typo in tool name | Check logs for registered tools |

---

**Last Updated:** 2026-01-27
**Version:** 1.0
