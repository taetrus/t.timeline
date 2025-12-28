# Spring AI Function Calling Implementation

## Overview

This document explains how the Timeline Viewer uses Spring AI 1.0.0-M4's function calling capabilities to enable the LLM to directly interact with timeline data through Java functions.

## What is Function Calling?

Function calling allows the LLM to invoke Java methods when it needs to:
- Query current system data
- Create new entities, SMs, or CMs
- Perform operations that require up-to-date information

Instead of loading all data into the context (which has token limits), the LLM can selectively call functions to retrieve only the data it needs.

## Architecture

### Component Flow

```
User Query → ChatClient → LLM Decision → Function Call → Java Method → Database → Response → LLM → User
```

1. User asks a question
2. ChatClient sends query + available function definitions to LLM
3. LLM decides which function(s) to call
4. Spring AI invokes the Java function
5. Function queries database and returns data
6. LLM receives function result and formulates answer
7. Response sent back to user

## Implementation

### 1. Function Definitions (TimelineFunctions.java)

```java
@Configuration
@RequiredArgsConstructor
public class TimelineFunctions {

    private final TimelineService timelineService;

    @Bean
    @Description("Get all entities in the timeline system")
    public Function<EmptyRequest, List<E>> getAllEntities() {
        return request -> timelineService.getAllEntities();
    }

    @Bean
    @Description("Get a specific entity by its ID")
    public Function<GetEntityRequest, E> getEntityById() {
        return request -> timelineService.getEntityById(request.id())
            .orElseThrow(() -> new IllegalArgumentException("Entity not found"));
    }

    // ... more functions
}
```

**Key Features**:
- `@Bean` - Registers function as Spring bean (required for auto-discovery)
- `@Description` - Describes function purpose to the LLM
- `Function<Input, Output>` - Type-safe function signature
- Jackson annotations on request DTOs for JSON schema generation

### 2. Request DTOs with JSON Schema

```java
@JsonInclude(JsonInclude.Include.NON_NULL)
@JsonClassDescription("Request to get SMs for an entity")
public record GetSMsRequest(
    @JsonProperty(required = true, value = "entityId")
    @JsonPropertyDescription("The ID of the entity whose SMs to retrieve")
    Long entityId
) {}
```

**Jackson Annotations**:
- `@JsonClassDescription` - Describes the request object
- `@JsonProperty` - Marks required fields and provides JSON names
- `@JsonPropertyDescription` - Describes individual parameters

These annotations generate JSON schemas that the LLM uses to understand how to call the functions.

### 3. AI Service with Function Calling (TimelineAIService.java)

```java
String response = chatClient.prompt()
    .system(systemPrompt)
    .user(userMessage)
    .options(OpenAiChatOptions.builder()
        .withModel(model)
        .withTemperature(temperature)
        .withMaxTokens(maxTokens)
        .withFunction("getAllEntities")
        .withFunction("getEntityById")
        .withFunction("getStateMachinesForEntity")
        .withFunction("getConcurrentModesForStateMachine")
        .withFunction("createEntity")
        .withFunction("createStateMachine")
        .withFunction("createConcurrentMode")
        .build())
    .call()
    .content();
```

**Key Points**:
- `.withFunction("functionName")` - Registers each function by bean name
- Function names must match the `@Bean` method names
- LLM receives function definitions along with the user's question
- Spring AI handles function invocation automatically

## Available Functions

### Query Functions

#### 1. getAllEntities
**Description**: Get all entities in the timeline system
**Parameters**: None
**Returns**: `List<E>`
**Example LLM Usage**: "How many entities are there?"

#### 2. getEntityById
**Description**: Get a specific entity by its ID
**Parameters**:
- `id` (Long) - The entity ID
**Returns**: `E`
**Example LLM Usage**: "Show me entity with ID 1"

#### 3. getStateMachinesForEntity
**Description**: Get all SMs for a specific entity
**Parameters**:
- `entityId` (Long) - The entity ID
**Returns**: `List<SM>`
**Example LLM Usage**: "What SMs does E1 have?"

#### 4. getConcurrentModesForStateMachine
**Description**: Get all CMs for a specific SM
**Parameters**:
- `smId` (Long) - The SM ID
**Returns**: `List<CM>`
**Example LLM Usage**: "Show CMs in SM2"

### Create Functions

#### 5. createEntity
**Description**: Create a new entity
**Parameters**:
- `name` (String) - The entity name
**Returns**: `E`
**Example LLM Usage**: "Create a new entity called E9"

#### 6. createStateMachine
**Description**: Create a new SM for an entity
**Parameters**:
- `entityId` (Long) - The entity ID
- `name` (String) - The SM name
- `startTime` (String) - ISO-8601 format
- `endTime` (String) - ISO-8601 format
**Returns**: `SM`
**Validation**: SMs must be non-overlapping and contiguous
**Example LLM Usage**: "Create SM for E1 from 10:00 to 10:15"

#### 7. createConcurrentMode
**Description**: Create a new CM within an SM
**Parameters**:
- `smId` (Long) - The SM ID
- `name` (String) - The CM name
- `startTime` (String) - ISO-8601 format
- `endTime` (String) - ISO-8601 format
**Returns**: `CM`
**Validation**: CMs must be fully contained within parent SM
**Example LLM Usage**: "Add a CM to SM3 from 10:05 to 10:10"

## How Function Calling Works

### Request Flow Example

**User**: "How many SMs does E1 have?"

**Step 1**: LLM receives:
- User question
- System prompt with domain model rules
- Available functions with descriptions

**Step 2**: LLM decides to call:
```json
{
  "function": "getStateMachinesForEntity",
  "arguments": {
    "entityId": 1
  }
}
```

**Step 3**: Spring AI invokes:
```java
getStateMachinesForEntity().apply(new GetSMsRequest(1L))
```

**Step 4**: Function returns:
```json
[
  {
    "id": 1,
    "entityId": 1,
    "name": "SM1",
    "startTime": "2024-12-28T10:00:00Z",
    "endTime": "2024-12-28T10:05:00Z"
  },
  {
    "id": 2,
    "entityId": 1,
    "name": "SM2",
    ...
  }
]
```

**Step 5**: LLM formulates response:
"E1 has 3 state machines: SM1, SM2, and SM3."

### Multi-Step Function Calls

The LLM can chain multiple function calls:

**User**: "Create a new entity E9 and add an SM to it"

**LLM Actions**:
1. Call `createEntity({ "name": "E9" })` → Returns `E` with id=9
2. Call `createStateMachine({ "entityId": 9, "name": "SM25", ... })` → Returns `SM`
3. Respond: "I've created entity E9 and added SM25 to it."

## Advantages over Context-Based Prompting

### Context-Based (Old Approach)
```
❌ Loads ALL data into every request
❌ Token limit issues with large datasets
❌ Slower - processes unnecessary data
❌ Read-only - can't create data
❌ Stale data (loaded at request time)
```

### Function Calling (New Approach)
```
✅ Loads only needed data
✅ Scales to large datasets
✅ Faster - selective queries
✅ Can create and modify data
✅ Always current data
```

## OpenRouter Compatibility

Not all models support function calling. Recommended models:

**Supported**:
- `openai/gpt-4-turbo` - Best function calling support
- `openai/gpt-3.5-turbo` - Good support, cheaper
- `anthropic/claude-3-sonnet` - Excellent support
- `mistralai/mixtral-8x7b-instruct` - Good support

**Limited/No Support**:
- `mistralai/devstral-2512:free` - May not support function calling
- Most free models - Limited or no function calling

**Configuration**:
```yaml
spring:
  ai:
    openai:
      chat:
        options:
          model: openai/gpt-3.5-turbo  # Use a function-calling compatible model
```

## Error Handling

### Function Execution Errors

Functions can throw exceptions that the LLM will see:

```java
public Function<GetEntityRequest, E> getEntityById() {
    return request -> timelineService.getEntityById(request.id())
        .orElseThrow(() -> new IllegalArgumentException(
            "Entity not found with ID: " + request.id()));
}
```

The LLM receives the error and can:
- Explain to the user why the operation failed
- Suggest corrective actions
- Try alternative functions

### Validation Errors

When creating data, validation errors are caught:

```java
@Bean
@Description("Create a new SM. SMs must be non-overlapping and contiguous")
public Function<CreateSMRequest, SM> createStateMachine() {
    return request -> {
        // TimelineService.createStateMachine validates:
        // - No overlapping SMs
        // - Contiguous intervals
        // - Valid time ranges
        // Throws IllegalStateException if validation fails
        return timelineService.createStateMachine(...);
    };
}
```

The LLM can explain validation failures to users.

## Testing Function Calling

### Manual Testing

Start the application and try these queries:

**Query Examples**:
```
"How many entities are there?"
"Show me all SMs for E1"
"What CMs are in SM2?"
"Which entity has the most SMs?"
"What's the total duration of E3?"
```

**Create Examples**:
```
"Create a new entity called E9"
"Add an SM to E1 from 11:00 to 11:15 called SM_Test"
"Create a CM in SM1 from 10:01 to 10:04"
```

### Monitoring Function Calls

Enable DEBUG logging to see function invocations:

```yaml
logging:
  level:
    org.springframework.ai: DEBUG
    com.kk.timeline.ai: DEBUG
```

You'll see logs like:
```
Processing chat message with function calling: How many entities are there?
Function called: getAllEntities
Function result: [E{id=1, name='E1'}, E{id=2, name='E2'}, ...]
AI response: There are 8 entities in the system.
```

## Performance Considerations

### Function Call Overhead

Each function call adds latency:
- Function invocation: ~1-10ms
- Database query: ~10-50ms
- Network to LLM: ~500-2000ms (per call)

**Optimization**: LLM is smart enough to:
- Batch related queries when possible
- Cache results within a conversation
- Minimize unnecessary calls

### Token Usage

Function calling uses tokens for:
- Function definitions (sent with each request)
- Function arguments (LLM → Spring AI)
- Function results (Spring AI → LLM)
- Final response (LLM → User)

**Typical breakdown**:
- Function definitions: ~500-1000 tokens
- Each function call: ~50-200 tokens
- Function results: ~100-500 tokens per call
- Total: ~1000-3000 tokens per query

## Security Considerations

### Input Validation

All function inputs should be validated:

```java
public record CreateSMRequest(
    @JsonProperty(required = true, value = "entityId")
    @JsonPropertyDescription("The ID of the entity")
    Long entityId,  // Validated in TimelineService

    @JsonProperty(required = true, value = "startTime")
    @JsonPropertyDescription("ISO-8601 format")
    String startTime  // Parsed and validated
) {}
```

### Authorization

Currently, all functions are public. For production:

```java
@Bean
@Description("Delete an entity (admin only)")
@PreAuthorize("hasRole('ADMIN')")
public Function<DeleteEntityRequest, Void> deleteEntity() {
    return request -> {
        // Check permissions
        // Delete entity
        return null;
    };
}
```

### Rate Limiting

Implement rate limiting to prevent:
- Excessive function calls
- Database overload
- Cost overruns

```java
@Bean
public Function<CreateEntityRequest, E> createEntity() {
    return request -> {
        // Check rate limit for this user
        // Create entity
        return timelineService.createEntity(request.name());
    };
}
```

## Future Enhancements

### 1. Bulk Operations

```java
@Bean
@Description("Create multiple entities at once")
public Function<CreateEntitiesRequest, List<E>> createEntitiesBulk() {
    return request -> request.names().stream()
        .map(timelineService::createEntity)
        .toList();
}
```

### 2. Complex Queries

```java
@Bean
@Description("Find overlapping SMs across all entities")
public Function<EmptyRequest, List<SMOverlap>> findOverlappingSMs() {
    return request -> timelineService.findAllOverlaps();
}
```

### 3. Data Analysis

```java
@Bean
@Description("Calculate statistics for all entities")
public Function<EmptyRequest, TimelineStatistics> getStatistics() {
    return request -> timelineService.calculateStatistics();
}
```

### 4. Streaming Results

For large datasets:

```java
@Bean
@Description("Stream all entities")
public Function<EmptyRequest, Flux<E>> streamEntities() {
    return request -> timelineService.streamAllEntities();
}
```

## Troubleshooting

### Functions Not Being Called

**Symptom**: LLM doesn't use functions, provides generic answers

**Causes**:
1. Model doesn't support function calling
2. Function names don't match bean names
3. Function descriptions are unclear

**Solutions**:
1. Use a function-calling compatible model
2. Verify `.withFunction("exactBeanName")`
3. Improve function descriptions

### Function Call Errors

**Symptom**: `IllegalArgumentException` or `IllegalStateException`

**Causes**:
1. Invalid parameters from LLM
2. Validation failures
3. Database constraints violated

**Solutions**:
1. Add better parameter descriptions
2. Handle exceptions gracefully
3. Provide clear error messages in exceptions

### Slow Response Times

**Symptom**: Requests take >10 seconds

**Causes**:
1. Too many function calls
2. Slow database queries
3. Large function results

**Solutions**:
1. Optimize function descriptions to reduce calls
2. Add database indexes
3. Limit result set sizes

## Conclusion

Spring AI's function calling provides a powerful way to integrate LLMs with your application:

**Benefits**:
- ✅ Dynamic data access
- ✅ Scalable to large datasets
- ✅ Can create/modify data
- ✅ Type-safe Java functions
- ✅ Automatic JSON schema generation

**Trade-offs**:
- ⚠️ Requires function-calling compatible models
- ⚠️ More complex than context-based prompting
- ⚠️ Additional latency per function call
- ⚠️ More tokens consumed

**Best Use Cases**:
- Large datasets that don't fit in context
- Dynamic data that changes frequently
- Applications that need data modification
- Multi-step workflows requiring multiple queries

The Timeline Viewer successfully uses function calling to provide a natural language interface to hierarchical timeline data, demonstrating the power and flexibility of Spring AI's function calling capabilities.
