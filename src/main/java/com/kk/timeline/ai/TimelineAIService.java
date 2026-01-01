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

    @Value("${spring.ai.openai.chat.options.temperature:0.7}")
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
                - E (Entities): Top-level tracked objects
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

                You have access to functions to query and create timeline data. Use them to answer user questions.
                When asked about timeline data, call the appropriate functions to retrieve current information.
                When asked to create new data, use the create functions and ensure data follows the validation rules.

                Always provide helpful, concise responses based on the data retrieved from function calls.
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

    /**
     * Generate dynamic UI components using AI.
     * Returns JSX code that can be rendered in the frontend.
     */
    public String generateUI(String uiRequest) {
        try {
            log.info("Processing UI generation request: {}", uiRequest);

            String systemPrompt = """
                You are an AI that generates React JSX code for timeline visualizations.

                When the user requests a UI component, you MUST call the generateTimelineUI or generateCustomVisualization tool.
                After calling the tool, return the generated JSX code to the user.

                IMPORTANT:
                - Always call one of the UI generation tools
                - Return the JSX code from the tool result
                - The JSX will be dynamically rendered in the browser
                - Keep the code simple and focused on the requested feature

                Available data through props:
                - entities: Array of Entity objects
                - Each entity has: id, name, stateMachines[]
                - Each stateMachine has: id, name, startTime, endTime, concurrentModes[]
                - Each concurrentMode has: id, name, startTime, endTime
                """;

            List<Message> messages = List.of(
                new SystemMessage(systemPrompt),
                new UserMessage(uiRequest)
            );

            OpenAiChatOptions options = OpenAiChatOptions.builder()
                .model(model)
                .temperature(0.3) // Lower temperature for code generation
                .maxTokens(2000) // More tokens for code
                .toolCallbacks(toolCallbackProvider.getToolCallbacks())
                .build();

            Prompt prompt = new Prompt(messages, options);
            ChatResponse chatResponse = chatModel.call(prompt);
            String response = chatResponse.getResult().getOutput().getText();

            log.info("UI generation response: {}", response);
            return response;

        } catch (Exception e) {
            log.error("Error generating UI", e);
            return "Error generating UI: " + e.getMessage();
        }
    }
}
