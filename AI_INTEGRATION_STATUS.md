# AI Integration Status

## Current Status

The AI chat integration is **implemented but requires configuration** to work with OpenRouter.

## The Issue

You're encountering `HTTP 405 - No response body available` because:

1. **OpenRouter requires specific HTTP headers** that Spring AI doesn't send by default:
   - `HTTP-Referer` - Your application URL
   - `X-Title` - Your application name

2. Spring AI 1.1.2's OpenAI client doesn't have a simple way to add custom headers without creating complex bean configurations.

## Solutions

### Option 1: Use the Application Without AI Chat (Recommended for Now)

The timeline visualization and REST API work perfectly without the AI chat:

1. **Timeline Visualization**: Fully functional
   - View entities, state machines, and concurrent modes
   - Interactive SVG graph
   - Time-based layout

2. **REST API**: Fully functional
   - `GET /api/timeline/entities` - View all data
   - `POST /api/timeline/entities` - Create entities
   - `POST /api/timeline/state-machines` - Create SMs
   - `POST /api/timeline/concurrent-modes` - Create CMs

Simply don't use the chat panel on the right side of the UI.

###Option 2: Use Your Company's LLM

If your company's LLM endpoint is truly OpenAI-compatible (not requiring extra headers), it should work:

```bash
# Set environment variables
set OPENAI_API_KEY=your-company-api-key
set OPENAI_BASE_URL=https://your-company-llm.com/v1
set OPENAI_MODEL=your-model-name

# Restart backend
mvn spring-boot:run
```

### Option 3: Fix OpenRouter Integration (Advanced)

To make OpenRouter work, you need to add custom HTTP headers. Here's how:

**Create**: `src/main/java/com/kk/timeline/config/RestClientCustomizer.java`

```java
package com.kk.timeline.config;

import org.springframework.boot.web.client.RestClient;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.client.RestClient.Builder;

@Configuration
public class RestClientCustomizer {

    @Bean
    public RestClient.Builder restClientBuilder() {
        return RestClient.builder()
            .defaultHeader("HTTP-Referer", "https://github.com/your-username/timeline")
            .defaultHeader("X-Title", "Timeline Viewer");
    }
}
```

However, this might not work with Spring AI 1.1.2's auto-configuration.

### Option 4: Direct HTTP Calls (Workaround)

Replace the Spring AI integration with direct HTTP calls to OpenRouter:

1. Add HTTP client dependency to `pom.xml`
2. Create a custom service that calls OpenRouter's API directly
3. Format requests according to OpenRouter's requirements

This is more work but gives you complete control.

## What Works Right Now

✅ **Backend API**: Fully functional
- Entity management
- State machine creation with validation
- Concurrent mode management
- Data retrieval endpoints

✅ **Frontend**: Fully functional
- Timeline graph visualization
- Data display
- Navigation

❌ **AI Chat**: Needs additional configuration for OpenRouter

## Quick Test

To verify everything else works:

1. **Start Backend**:
   ```bash
   mvn spring-boot:run
   ```

2. **Test API**:
   ```bash
   curl http://localhost:8080/api/timeline/entities
   ```
   You should see JSON with 2 entities and their timelines.

3. **Start Frontend**:
   ```bash
   cd frontend
   npm install
   npm run dev
   ```

4. **Open Browser**: http://localhost:3000
   You should see the timeline graph with colored bars.

## Recommendation

For your use case (in-company LLM), I recommend:

1. **Test with your company's LLM endpoint first**
   - If it's truly OpenAI-compatible, it should work out of the box
   - No extra headers needed

2. **If that doesn't work**, use the application without AI chat
   - The timeline visualization is the main feature
   - AI was meant as an enhancement

3. **For production**, consider implementing Option 4
   - Direct HTTP calls give you full control
   - You can add any headers your LLM requires
   - More reliable than depending on Spring AI's auto-configuration

## Testing Your Company LLM

Try this test:

```bash
# Test your company's endpoint
curl YOUR_COMPANY_LLM_URL/v1/chat/completions \
  -H "Authorization: Bearer YOUR_API_KEY" \
  -H "Content-Type: application/json" \
  -d '{
    "model": "your-model-name",
    "messages": [{"role": "user", "content": "Hello"}]
  }'
```

If this works, then setting:
```bash
set OPENAI_API_KEY=your-company-api-key
set OPENAI_BASE_URL=your-company-llm-url/v1
set OPENAI_MODEL=your-model-name
```

Should make the AI chat work in the application.

## Summary

- **Timeline application**: ✅ Working perfectly
- **REST API**: ✅ Working perfectly
- **AI Chat with OpenRouter**: ❌ Needs header customization
- **AI Chat with company LLM**: ⚠️ Should work if endpoint is OpenAI-compatible

The core functionality (timeline visualization and data management) is complete and working. The AI chat is an optional enhancement that requires proper API configuration.
