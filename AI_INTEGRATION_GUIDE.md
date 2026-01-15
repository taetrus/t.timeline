# AI Integration Guide for Timeline Viewer

> Status: This document predates the EM/SM/CM naming and live feed updates.
> Current naming uses EM/SM/CM with tool names like `getAllEMs`, `createEM`, and endpoints like `/api/timeline/ems`.
> For current details, see `docs/backend/AI_INTEGRATION.md`.

## Overview

This document explains how the Timeline Viewer application integrates AI capabilities using Spring AI and OpenRouter to provide natural language query functionality over hierarchical timeline data.

## Architecture

### Components

1. **Spring AI Framework** - Provides abstraction layer for LLM integration
2. **OpenRouter API** - LLM gateway that provides access to various AI models
3. **ChatClient** - Spring AI's fluent API for chat interactions
4. **Context-Based Prompting** - Loads current timeline data into each request

## Implementation Details

### 1. Configuration Layer

#### OpenRouterHeadersProperties.java
```java
@ConfigurationProperties(prefix = "app.openrouter")
public record OpenRouterHeadersProperties(String referer, String title) {
}
```

**Purpose**: Externalize OpenRouter-specific header configuration.

**Why needed**: OpenRouter requires `HTTP-Referer` and `X-Title` headers for analytics and identification. These are configured via application properties.

#### ChatClientConfiguration.java
```java
@Configuration
@EnableConfigurationProperties(OpenRouterHeadersProperties.class)
public class ChatClientConfiguration {

    @Bean
    public ChatClient chatClient(ChatClient.Builder builder) {
        return builder.build();
    }

    @Bean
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
}
```

**Key Insight**: The `RestClientCustomizer` bean is automatically discovered by Spring Boot and applied to **all** RestClient instances, including those used internally by Spring AI. This is the critical pattern that solves the HTTP 405 error that occurs when required headers are missing.

### 2. AI Service Layer

#### TimelineAIService.java

```java
@Service
@RequiredArgsConstructor
@Slf4j
public class TimelineAIService {
    private final ChatClient chatClient;
    private final TimelineService timelineService;

    public String chat(String userMessage) {
        String systemPrompt = buildSystemPrompt();
        String fullPrompt = systemPrompt + "\n\nUser question: " + userMessage;

        String response = chatClient.prompt()
            .user(fullPrompt)
            .options(OpenAiChatOptions.builder()
                .withModel(model)
                .withTemperature(temperature)
                .withMaxTokens(maxTokens)
                .build())
            .call()
            .content();

        return response;
    }
}
```

**Design Pattern**: Function Calling

The application now uses Spring AI 1.1.2's stable function calling capabilities to enable dynamic data access.

#### System Prompt Structure

```
You are an AI assistant for a timeline visualization system...

Data Model:
- E (EMs): Top-level tracked objects
- SM: Time-bound intervals belonging to EMs
  * SMs for an EM are non-overlapping and contiguous
  * Format: [startTime, endTime) - inclusive start, exclusive end
- CM: Time-bound intervals nested within SMs
  * CMs must be fully contained within their parent SM
  * At most one CM active at any instant per SM

===== CURRENT SYSTEM DATA =====

EM: E1 (ID: 1)
  SM: SM1 (ID: 1) [2024-01-01T10:00:00Z to 2024-01-01T10:05:00Z]
    CM: CM1 (ID: 1) [2024-01-01T10:01:00Z to 2024-01-01T10:04:00Z]
  SM: SM2 (ID: 2) [2024-01-01T10:05:00Z to 2024-01-01T10:12:00Z]
...

===== END OF SYSTEM DATA =====
```

**Why This Works**:
- LLM receives complete context about domain model rules
- All current data is visible to the LLM
- LLM can answer queries about existing data accurately
- No need for complex function calling infrastructure

### 3. Configuration Properties

#### application.yml
```yaml
spring:
  ai:
    openai:
      api-key: ${OPENAI_API_KEY:your-api-key-here}
      base-url: ${OPENAI_BASE_URL:https://openrouter.ai/api}
      chat:
        options:
          model: ${OPENAI_MODEL:mistralai/devstral-2512:free}
          temperature: 0.7
          max-tokens: 500

app:
  openrouter:
    referer: https://github.com/timeline-viewer
    title: Timeline Viewer
```

**Environment Variables**:
- `OPENAI_API_KEY` - Your OpenRouter API key
- `OPENAI_BASE_URL` - OpenRouter API endpoint (default: https://openrouter.ai/api)
- `OPENAI_MODEL` - Model to use (default: mistralai/devstral-2512:free)

## Use Case Breakdown

### What the AI Can Do

1. **Query Timeline Data**
   - "How many EMs are in the system?"
   - "What SMs does E1 have?"
   - "Show me the timeline for E2"
   - "Which CMs are in SM3?"

2. **Understand Temporal Relationships**
   - "What's the total duration of E1?"
   - "Which SM is longest?"
   - "Are there any overlapping SMs?"

3. **Explain Domain Rules**
   - "What are the constraints for CMs?"
   - "Can SMs overlap?"
   - "What does non-overlapping mean?"

### What the AI Can Also Do

1. **Create Data** - Function calling enables creating new EMs, SMs, and CMs
2. **Validate Constraints** - Business rules are enforced through service layer
3. **Multi-step Operations** - LLM can chain multiple function calls together

## Alternative Approaches Considered

### 1. Context-Based Prompting (Previous Implementation)

**Approach**: Load all timeline data into the system prompt for each request.

**Why Replaced**:
- Token limit issues with large datasets
- Slower - processes unnecessary data
- Read-only - couldn't create or modify data
- Stale data (loaded at request time)
- Spring AI 1.1.2's function calling is now stable and production-ready

### 2. Direct HTTP Calls (Previous Implementation)

**Approach**: Bypass Spring AI entirely and make direct HTTP calls to OpenRouter.

```java
private String callChatAPI(String message) throws Exception {
    RestTemplate restTemplate = new RestTemplate();
    HttpHeaders headers = new HttpHeaders();
    headers.setBearerAuth(apiKey);
    headers.set("HTTP-Referer", "https://github.com/timeline-viewer");
    headers.set("X-Title", "Timeline Viewer");
    // ... make request
}
```

**Why Replaced**:
- Duplicates functionality that Spring AI provides
- Harder to maintain
- No benefit over using Spring AI's ChatClient
- `RestClientCustomizer` pattern solves the header injection problem cleanly

## Technical Challenges Solved

### Challenge 1: HTTP 405 Error with OpenRouter

**Problem**: Spring AI's default configuration doesn't send required OpenRouter headers.

**Solution**: Use `RestClientCustomizer` bean to inject headers globally.

**Why It Works**: Spring Boot auto-configuration applies all `RestClientCustomizer` beans to all RestClient instances, including those created by Spring AI internally.

### Challenge 2: Spring AI API Compatibility

**Problem**: Spring AI API evolved from milestone (M4) to stable (1.1.2) releases.

**Solution**: Spring AI 1.1.2 provides a stable, production-ready API:
- `.withModel()` - Set model configuration
- `.withTemperature()` - Set temperature
- `.content()` - Get response content
- `.withFunction()` - Register function calling

### Challenge 3: Context Size Management

**Problem**: Loading all timeline data into prompts could exceed token limits.

**Current Approach**:
- Acceptable for 8-10 EMs with 3-4 SMs each
- Each EM ~5-10 lines of text
- Total context: ~500-1000 tokens

**Future Considerations**:
- For larger datasets, implement pagination or filtering
- Use embeddings and vector search for semantic queries
- Implement streaming responses for longer conversations

## Performance Characteristics

### Request Flow
1. User sends message via `/api/ai/chat` endpoint
2. `TimelineAIService.chat()` is called
3. `buildSystemPrompt()` queries database for all EMs/SMs/CMs
4. Full context + user message sent to ChatClient
5. ChatClient makes HTTP request to OpenRouter with proper headers
6. OpenRouter routes to selected LLM (e.g., Mistral)
7. LLM response returned through Spring AI layers
8. Response sent back to frontend

### Latency Breakdown
- Database query: ~10-50ms (in-memory H2)
- Prompt construction: ~1-5ms
- Network to OpenRouter: ~100-500ms
- LLM inference: ~500-3000ms (varies by model)
- **Total**: ~1-4 seconds typical

### Optimization Opportunities
1. **Cache system prompt** - Only rebuild when data changes
2. **Streaming responses** - Use Server-Sent Events for progressive display
3. **Model selection** - Faster models for simple queries
4. **Request batching** - Multiple queries in conversation context

## Production Considerations

### Security
1. **API Key Management**
   - Never commit API keys to version control
   - Use environment variables or secret management
   - Rotate keys regularly

2. **Rate Limiting**
   - Implement user-based rate limiting
   - Track OpenRouter usage/costs
   - Set max token limits per request

3. **Input Validation**
   - Sanitize user messages
   - Limit message length
   - Filter potentially harmful content

### Monitoring
1. **Metrics to Track**
   - Request count and latency
   - Token usage (input/output)
   - Error rates by type
   - Model performance

2. **Logging**
   - Log all AI interactions for audit
   - Track conversation context size
   - Monitor unusual patterns

### Cost Management
1. **Token Optimization**
   - Minimize system prompt size
   - Use cheaper models for simple queries
   - Implement response caching

2. **Model Selection**
   - Free tier models: `mistralai/devstral-2512:free`
   - Production: Consider paid models for better quality
   - Balance cost vs. quality based on use case

## Implemented Features

### 1. Conversation History (IMPLEMENTED)
Session-based conversation history is now implemented:
```java
private final Map<String, ChatSession> chatSessions = new ConcurrentHashMap<>();
// Max 20 messages per session, 30-minute TTL, automatic cleanup
```

Features:
- Context-aware follow-up questions ("What SMs does it have?")
- Session cleanup every 5 minutes via `@Scheduled`
- Clear button in UI to reset conversation
- SessionId returned in API responses

### 2. Comprehensive CRUD Functions (IMPLEMENTED)
24 tools now available:
- Query: getAllEMs, getEMById, getEMByName, countEMs, etc.
- Create: createEM, createStateMachine, createConcurrentMode
- Update: updateEM, updateStateMachine, updateConcurrentMode
- Delete: deleteEM, deleteStateMachine, deleteConcurrentMode
- System: getCurrentDateTime (helps LLM know current year is 2026)

## Future Enhancements

### 3. Streaming Responses
Use Spring AI's streaming API:
```java
Flux<String> stream = chatClient.prompt()
    .user(message)
    .stream()
    .content();
```

### 4. Multi-Model Support
Allow users to choose different models:
- Fast/cheap for simple queries
- Powerful/expensive for complex analysis
- Specialized models for specific tasks

### 5. Embeddings and Vector Search
For large datasets:
- Generate embeddings for all EMs
- Store in vector database
- Use semantic search to find relevant context
- Only include relevant data in prompt

## Example Queries

### Basic Queries
```
Q: How many EMs are there?
A: There are 8 EMs in the system (E1 through E8).

Q: What SMs does E1 have?
A: E1 has 3 state machines:
   - SM1: [10:00:00 to 10:05:00]
   - SM2: [10:05:00 to 10:12:00]
   - SM3: [10:12:00 to 10:18:00]

Q: Show timeline for E3
A: E3's timeline spans from 10:06:00 to 10:35:00 (29 minutes total):
   - SM9: [10:06:00 to 10:11:00]
   - SM10: [10:11:00 to 10:19:00] containing CM8
   - SM11: [10:19:00 to 10:27:00] containing CM9
   - SM12: [10:27:00 to 10:35:00] containing CM10
```

### Advanced Queries
```
Q: Which EM has the longest total duration?
A: [AI analyzes all EMs and calculates durations]

Q: Are there any CMs that overlap?
A: No, the system constraints ensure that at most one CM can be
   active at any instant per SM.

Q: What's the average SM duration?
A: [AI calculates from all SM data in context]
```

## Troubleshooting

### HTTP 405 Error
**Symptom**: `org.springframework.ai.retry.NonTransientAiException: HTTP 405`

**Cause**: Missing OpenRouter headers

**Solution**: Verify `RestClientCustomizer` bean is registered and headers are configured in `application.yml`

### HTTP 401 Unauthorized
**Symptom**: Authentication failure

**Cause**: Invalid or missing API key

**Solution**:
```powershell
$env:OPENAI_API_KEY="sk-or-v1-YOUR-KEY-HERE"
```

### Empty or Incomplete Responses
**Symptom**: AI returns partial or empty responses

**Cause**: Token limit exceeded or timeout

**Solution**: Reduce `max-tokens` or simplify system prompt

## References

- [Spring AI Documentation](https://docs.spring.io/spring-ai/reference/)
- [OpenRouter API Docs](https://openrouter.ai/docs)
- [OpenAI API Reference](https://platform.openai.com/docs/api-reference)
- [RestClientCustomizer JavaDoc](https://docs.spring.io/spring-boot/docs/current/api/org/springframework/boot/web/client/RestClientCustomizer.html)

## Conclusion

This AI integration demonstrates a production-ready approach to adding LLM capabilities to a Spring Boot application:

1. **Function Calling**: Spring AI 1.1.2 provides stable function calling for dynamic data access
2. **Production-Ready**: Proper configuration, error handling, and monitoring
3. **Extensible**: Easy to add new functions and capabilities
4. **Cost-Conscious**: Uses free models for development, configurable for production

The key innovations are:
- Using `RestClientCustomizer` to solve OpenRouter's header requirements
- Leveraging Spring AI 1.1.2's stable function calling for data operations
- Enforcing business rules through service layer validation

