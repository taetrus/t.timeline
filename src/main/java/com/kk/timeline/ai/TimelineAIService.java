package com.kk.timeline.ai;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.SystemMessage;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.openai.OpenAiChatOptions;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.ApplicationContext;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.function.Function;

@Service
@RequiredArgsConstructor
@Slf4j
public class TimelineAIService {

    private final ChatModel chatModel;
    private final ApplicationContext applicationContext;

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

            // Get all function beans from the context
            List<String> functionNames = List.of(
                "getAllEntities",
                "getEntityById",
                "getStateMachinesForEntity",
                "getConcurrentModesForStateMachine",
                "createEntity",
                "createStateMachine",
                "createConcurrentMode"
            );

            // Configure options with explicit function callbacks
            OpenAiChatOptions options = OpenAiChatOptions.builder()
                .model(model)
                .temperature(temperature)
                .maxTokens(maxTokens)
                .functionCallbacks(functionNames.stream()
                    .map(name -> {
                        try {
                            Function<?, ?> function = applicationContext.getBean(name, Function.class);
                            return org.springframework.ai.model.function.FunctionCallbackWrapper.builder(function)
                                .withName(name)
                                .withDescription(getDescription(name))
                                .build();
                        } catch (Exception e) {
                            log.warn("Failed to register function: {}", name, e);
                            return null;
                        }
                    })
                    .filter(java.util.Objects::nonNull)
                    .toList())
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

    private String getDescription(String functionName) {
        return switch (functionName) {
            case "getAllEntities" -> "Get all entities in the timeline system";
            case "getEntityById" -> "Get a specific entity by its ID";
            case "getStateMachinesForEntity" -> "Get all SMs for a specific entity";
            case "getConcurrentModesForStateMachine" -> "Get all CMs for a specific SM";
            case "createEntity" -> "Create a new entity in the timeline system";
            case "createStateMachine" -> "Create a new SM for an entity. SMs must be non-overlapping and contiguous within an entity. Time format: ISO-8601 (e.g., 2024-01-01T10:00:00Z)";
            case "createConcurrentMode" -> "Create a new CM within an SM. CMs must start at or after the SM start time but may extend beyond SM end time. Time format: ISO-8601 (e.g., 2024-01-01T10:00:00Z)";
            default -> "";
        };
    }
}
