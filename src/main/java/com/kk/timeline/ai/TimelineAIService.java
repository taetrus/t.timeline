package com.kk.timeline.ai;

import com.kk.timeline.service.TimelineService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.openai.OpenAiChatOptions;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
@Slf4j
public class TimelineAIService {

    private final ChatClient chatClient;
    private final TimelineService timelineService;

    @Value("${spring.ai.openai.chat.options.model}")
    private String model;

    @Value("${spring.ai.openai.chat.options.temperature:0.7}")
    private Double temperature;

    @Value("${spring.ai.openai.chat.options.max-tokens:500}")
    private Integer maxTokens;

    public String chat(String userMessage) {
        try {
            log.info("Processing chat message: {}", userMessage);

            // Build context-aware prompt with current timeline data
            String systemPrompt = buildSystemPrompt();
            String fullPrompt = systemPrompt + "\n\nUser question: " + userMessage;

            // Use Spring AI's ChatClient with OpenRouter
            String response = chatClient.prompt()
                    .user(fullPrompt)
                    .options(OpenAiChatOptions.builder().
                            withModel(model).
                            withTemperature(temperature).
                            withMaxTokens(maxTokens).
                            build())
                    .call()
                    .content();

            log.info("AI response: {}", response);
            return response;

        } catch (Exception e) {
            log.error("Error calling AI model", e);
            return "I encountered an error processing your request: " + e.getMessage();
        }
    }

    private String buildSystemPrompt() {
        StringBuilder sb = new StringBuilder();
        sb.append("You are an AI assistant for a timeline visualization system that tracks hierarchical data:\n\n");
        sb.append("Data Model:\n");
        sb.append("- E (Entities): Top-level tracked objects\n");
        sb.append("- SM: Time-bound intervals belonging to entities\n");
        sb.append("  * SMs for an entity are non-overlapping and contiguous\n");
        sb.append("  * Format: [startTime, endTime) - inclusive start, exclusive end\n");
        sb.append("- CM: Time-bound intervals nested within SMs\n");
        sb.append("  * CMs must be fully contained within their parent SM\n");
        sb.append("  * At most one CM active at any instant per SM\n");
        sb.append("  * Format: [startTime, endTime) - inclusive start, exclusive end\n\n");

        sb.append("Time Format: ISO-8601 (e.g., \"2024-01-01T00:00:00Z\")\n\n");

        // Add current data context
        sb.append("===== CURRENT SYSTEM DATA =====\n\n");
        var entities = timelineService.getAllEntities();

        if (entities.isEmpty()) {
            sb.append("No entities exist in the system yet.\n");
        } else {
            for (var entity : entities) {
                sb.append("Entity: ").append(entity.getName()).append(" (ID: ").append(entity.getId()).append(")\n");
                var sms = timelineService.getStateMachinesForEntity(entity.getId());

                if (sms.isEmpty()) {
                    sb.append("  No SMs\n");
                } else {
                    for (var sm : sms) {
                        sb.append("  SM: ").append(sm.getName())
                                .append(" (ID: ").append(sm.getId()).append(")")
                                .append(" [").append(sm.getStartTime()).append(" to ").append(sm.getEndTime()).append("]\n");

                        var cms = timelineService.getConcurrentModesForStateMachine(sm.getId());
                        if (cms.isEmpty()) {
                            sb.append("    No CMs\n");
                        } else {
                            for (var cm : cms) {
                                sb.append("    CM: ").append(cm.getName())
                                        .append(" (ID: ").append(cm.getId()).append(")")
                                        .append(" [").append(cm.getStartTime()).append(" to ").append(cm.getEndTime()).append("]\n");
                            }
                        }
                    }
                }
                sb.append("\n");
            }
        }

        sb.append("===== END OF SYSTEM DATA =====\n\n");
        sb.append("Please provide helpful, concise responses based on the timeline data shown above.\n");
        sb.append("If asked about data not present, indicate that it doesn't exist in the current system.\n");

        return sb.toString();
    }
}
