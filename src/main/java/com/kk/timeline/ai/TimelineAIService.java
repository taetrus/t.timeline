package com.kk.timeline.ai;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.SystemMessage;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.openai.OpenAiChatOptions;
import org.springframework.ai.tool.ToolCallbackProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@RequiredArgsConstructor
@Slf4j
public class TimelineAIService {

    private final ChatModel chatModel;
    private final ToolCallbackProvider toolCallbackProvider;

    @Value("${spring.ai.openai.chat.options.model}")
    private String model;

    @Value("${spring.ai.openai.chat.options.temperature:0.2}")
    private Double temperature;

    @Value("${spring.ai.openai.chat.options.max-tokens:500}")
    private Integer maxTokens;

    public String chat(String userMessage) {
        try {
            log.info("Processing chat message with function calling: {}", userMessage);

            // Build system message with domain model explanation
            String systemPrompt = """
                You are an AI assistant for a timeline visualization system that tracks hierarchical data:

                Data Model:
                - E (Entities): Top-level tracked objects with startTime and endTime
                - SM: Time-bound intervals belonging to entities
                  * SMs for an entity are non-overlapping and contiguous
                  * Duration: 5-12 minutes typically
                  * Format: [startTime, endTime) - inclusive start, exclusive end
                - CM: Time-bound intervals nested within SMs
                  * CMs start at or after parent SM start time
                  * CMs may extend beyond parent SM end time
                  * Duration: 60-80% of parent SM duration
                  * At most one CM active at any instant per SM
                  * Format: [startTime, endTime) - inclusive start, exclusive end

                Time Format: ISO-8601 with seconds precision (e.g., "2024-01-01T10:00:00Z")
                Time Scale: Minutes and seconds (not days)

                *** CRITICAL TIMESTAMP RULES - READ CAREFULLY ***
                1. The current year is 2026. This is NOT the future - it is the present.
                2. Use the getCurrentDateTime tool if you need to verify the current date.
                3. When a tool returns a timestamp like "2026-01-02T19:12:22Z", you MUST report "2026-01-02T19:12:22Z".
                4. DO NOT change the year. DO NOT change 2026 to 2025 or any other year.
                5. Copy timestamps EXACTLY as returned by tools - character for character.
                6. If you see "2026" in tool output, your response MUST also contain "2026" - never "2025".
                7. Changing ANY part of a timestamp (including the year) is a critical error.
                8. Your training data cutoff does not affect the current date - trust the tool output.

                You have access to functions to:
                1. Query and create timeline data (getAllEntities, getEntityById, createEntity, etc.)
                2. Configure the timeline visualization (configureTimelineDisplay, filterTimelineByEntities,
                   filterTimelineByTimeRange, highlightTimelineElements, zoomTimeline, resetTimelineConfig)

                When asked about timeline data, call the appropriate query/create functions.
                When asked to modify the visualization (colors, filters, zoom, highlights), use the config functions.

                For config changes, ALWAYS include the returned JSON config in your response so the UI can apply it.
                Format config responses as:
                CONFIG_START
                {json config here}
                CONFIG_END

                Always provide helpful, concise responses based ONLY on actual tool results.
                Remember: 2026 is correct. Do not change it to 2025.
                """;

            // Build messages
            List<Message> messages = List.of(
                new SystemMessage(systemPrompt),
                new UserMessage(userMessage)
            );

            // Configure options with tool names referencing function beans
            OpenAiChatOptions options = OpenAiChatOptions.builder()
                .model(model)
                .temperature(temperature)
                .maxTokens(maxTokens)
                .toolCallbacks(toolCallbackProvider.getToolCallbacks())
                .build();

            // Call the chat model
            Prompt prompt = new Prompt(messages, options);
            ChatResponse chatResponse = chatModel.call(prompt);
            String response = chatResponse.getResult().getOutput().getText();

            log.info("AI response: {}", response);
            return response;

        } catch (Exception e) {
            log.error("Error calling AI model with function calling", e);
            return "I encountered an error processing your request: " + e.getMessage();
        }
    }
}
