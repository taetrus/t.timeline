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

                CRITICAL RULES:
                1. ALWAYS use the EXACT timestamps returned by tool calls. NEVER make up, guess, or modify dates/times.
                2. When reporting data, copy timestamps exactly as returned - do not paraphrase or approximate them.
                3. If a tool returns "2026-01-02T19:12:22.562356Z", report that EXACT value, not a different date.
                4. Today's date is based on the data in the system - use tool results as the source of truth.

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
