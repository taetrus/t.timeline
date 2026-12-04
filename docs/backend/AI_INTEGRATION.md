# AI Integration Design

## Purpose and Scope

The AI integration lets the UI chat with a Spring AI-backed model to query and mutate timeline data and to produce UI configuration updates. This document explains the AI runtime flow, tool registration, response parsing, and the configuration contract between the model and the UI.

## Key Classes and Responsibilities

- `src/main/java/com/kk/timeline/controller/AIController.java`
  - REST entry point for chat requests and session clearing.
  - Converts request DTOs into a `TimelineAIService.ChatResult` response.

- `src/main/java/com/kk/timeline/ai/TimelineAIService.java`
  - Builds the prompt (system + history + user message), calls the model, parses config markers, and manages session history.
  - Enforces chat session TTL and message limits via a scheduled cleanup task.

- `src/main/java/com/kk/timeline/mcp/McpServerConfiguration.java`
  - Registers tool callbacks using Spring AI `MethodToolCallbackProvider`.
  - Aggregates tools from `TimelineTools` and `TimelineConfigTools`.

- `src/main/java/com/kk/timeline/ai/TimelineTools.java`
  - Implements data tools (CRUD and queries for EMs, SMs, and CMs).
  - Formats timestamps in UTC using `AIResponseDTO` to avoid JVM timezone drift.

- `src/main/java/com/kk/timeline/ai/TimelineConfigTools.java`
  - Implements visualization configuration tools that return `TimelineConfigDTO` instances.
  - These tool responses are embedded in the model response for the frontend to apply.

- `src/main/java/com/kk/timeline/ai/AIResponseDTO.java`
  - DTOs for AI tool responses with explicit UTC formatting.

- `src/main/java/com/kk/timeline/dto/TimelineConfigDTO.java`
  - Schema for timeline configuration data passed from AI responses to the UI.

## End-to-End Chat Flow

1. Client posts to `POST /api/ai/chat` with `{ message, sessionId }`.
2. `AIController` calls `TimelineAIService.chat(message, sessionId)`.
3. `TimelineAIService` builds a message list:
   - System prompt (static string with data model rules and strict timestamp guidance).
   - Prior chat history from the session (user/assistant pairs only).
   - The current user message.
4. `OpenAiChatOptions` is constructed with model, temperature, max tokens, tool callbacks, and a tool context that holds a new `ConfigCapture`.
5. The `ChatModel` is invoked via `chatModel.call(prompt)`.
6. The config for the UI is the last `TimelineConfigDTO` a config tool recorded in the `ConfigCapture`. Any `CONFIG_START`/`CONFIG_END` block is removed from the text.
7. The clean text is stored in the session history, then returned as `ChatResult`.
8. The UI reads the optional config JSON and applies display changes.

## Tool Registration and Execution

Tool registration uses Spring AI method callbacks:

- `McpServerConfiguration.timelineToolCallbackProvider()` wires tools with:
  - `timelineTools` (data operations)
  - `timelineConfigTools` (visualization configuration)

The same `ToolCallbackProvider` bean serves the chat endpoint and the MCP server.

Tools are annotated with `@Tool` and parameters with `@ToolParam`. Spring AI exposes them to the model and executes them when the model requests a tool call.

## Tool Categories

### Data Tools (`TimelineTools`)

- Query tools: `getAllEMs`, `getEMById`, `getEMByName`, `getAllSMs`, `getAllCMs`,
  `getSMsForEM`, `getSMsForEMByName`, `getCMsForSM`, `getCMsForSMByName`,
  `getActiveSMsAt`, `getActiveCMsAt`, counts.
- Create tools: `createEM`, `createSM`, `createCM`.
- Update tools: `updateEM`, `updateSM`, `updateCM`.
- Delete tools: `deleteEM`, `deleteSM`, `deleteCM`.
- System tool: `getCurrentDateTime` (reinforces the 2026 timestamp rule).

Each tool delegates to `TimelineService` and returns UTC-formatted DTOs from `AIResponseDTO`.

### Configuration Tools (`TimelineConfigTools`)

These produce `TimelineConfigDTO` objects for the frontend. Examples:

- `configureTimelineDisplay` for colors, label visibility, and tick mode.
- `filterTimelineByEntities` and `filterTimelineByTimeRange`.
- `highlightTimelineElements` for emphasis overlays.
- `zoomTimeline` for zoom level and time range focus.
- `resetTimelineConfig` and `createCustomTimelineConfig`.

## Config Hand-off (ConfigCapture)

Config tools hand their result to the UI on the server side. The model does not retype the JSON.

- `TimelineAIService.chat()` puts a new `ConfigCapture` into the tool context under `ConfigCapture.KEY`. Spring AI passes the tool context to tools but does not send it to the model, and leaves `ToolContext` parameters out of the tool schema.
- Each `TimelineConfigTools` method takes a `ToolContext` and calls `ConfigCapture.capture(toolContext, dto)`. Its return value is unchanged, so the model and MCP clients still see the config.
- MCP calls pass a tool context without the key. The tools then skip the capture.
- The system prompt tells the model not to repeat the config JSON.

Fallback for older replies: `parseConfigFromResponse()` removes a `CONFIG_START`/`CONFIG_END` block from the text, also when it does not parse. Its parsed config is used only when no config tool ran. A reply that is empty after the removal becomes "The timeline view is updated."

Tests: `TimelineAIServiceConfigTest` covers a malformed block after a tool call, a block-only reply, the fallback parse, and the MCP-style tool context.

## Chat Sessions and Memory

- Sessions are stored in a `ConcurrentHashMap` keyed by UUID.
- A session stores only user and assistant messages; the system prompt is rebuilt per request.
- `MAX_HISTORY_MESSAGES = 20` limits stored messages per session.
- `SESSION_TTL_MINUTES = 30` expires sessions after inactivity.
- Cleanup runs every 5 minutes via `@Scheduled` in `TimelineAIService`.

## Timestamp and Timezone Rules

AI tooling is strict about timestamps:

- System prompt explicitly states the current year is 2026 and forbids alterations.
- `getCurrentDateTime` tool returns the server time in UTC and human-readable format.
- `AIResponseDTO` formats all tool response timestamps as UTC ISO-8601.
- `JacksonConfig` and `TimelineApplication` set the JVM to UTC.

## Error Handling

- Tool methods throw `IllegalArgumentException` or `IllegalStateException` on invalid requests.
- `TimelineAIService` catches exceptions and returns an error message with the original sessionId.
- Tool errors appear in logs via `Slf4j` and can be correlated by sessionId.

## Configuration Dependencies

- AI model settings are sourced from `application-openrouter.yml` or `application-lmstudio.yml`.
- OpenRouter headers are added via `ChatClientConfiguration` (RestClient) when `app.openrouter.enabled=true`.

## Design Considerations and Constraints

- Tool responses never mutate or read UI config state directly; they only return `TimelineConfigDTO`.
- Timeline data and display config are separate concerns with separate tool sets.
- The system prompt carries core domain rules; service-layer validation remains the source of truth.
