package com.kk.timeline.ai;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.kk.timeline.service.TimelineService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

@Service
@RequiredArgsConstructor
@Slf4j
public class TimelineAIService {

    private final TimelineService timelineService;
    private final ObjectMapper objectMapper = new ObjectMapper();

    @Value("${spring.ai.openai.api-key}")
    private String apiKey;

    @Value("${spring.ai.openai.base-url}")
    private String baseUrl;

    @Value("${spring.ai.openai.chat.options.model}")
    private String model;

    @Value("${spring.ai.openai.chat.options.temperature:0.7}")
    private Double temperature;

    @Value("${spring.ai.openai.chat.options.max-tokens:500}")
    private Integer maxTokens;

    public String chat(String userMessage) {
        try {
            // Create a context-aware prompt with current timeline data
            var entities = timelineService.getAllEntities();

            StringBuilder context = new StringBuilder();
            context.append("You are an AI assistant for a timeline visualization system.\n\n");
            context.append("Current system data:\n");

            for (var entity : entities) {
                context.append("- Entity: ").append(entity.getName()).append(" (ID: ").append(entity.getId()).append(")\n");
                var sms = timelineService.getStateMachinesForEntity(entity.getId());
                for (var sm : sms) {
                    context.append("  - State Machine: ").append(sm.getName())
                           .append(" (ID: ").append(sm.getId()).append(")")
                           .append(" [").append(sm.getStartTime()).append(" to ").append(sm.getEndTime()).append("]\n");
                    var cms = timelineService.getConcurrentModesForStateMachine(sm.getId());
                    for (var cm : cms) {
                        context.append("    - Concurrent Mode: ").append(cm.getName())
                               .append(" (ID: ").append(cm.getId()).append(")")
                               .append(" [").append(cm.getStartTime()).append(" to ").append(cm.getEndTime()).append("]\n");
                    }
                }
            }

            context.append("\nUser question: ").append(userMessage);
            context.append("\n\nPlease provide a helpful and concise response based on the timeline data shown above.");

            // Make direct HTTP call to OpenRouter/OpenAI API
            return callChatAPI(context.toString());

        } catch (Exception e) {
            log.error("Error calling AI model", e);
            return "I encountered an error processing your request. Error: " + e.getMessage();
        }
    }

    private String callChatAPI(String message) throws Exception {
        RestTemplate restTemplate = new RestTemplate();

        // Prepare headers with OpenRouter-specific requirements
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        headers.setBearerAuth(apiKey);
        headers.set("HTTP-Referer", "https://github.com/timeline-viewer");
        headers.set("X-Title", "Timeline Viewer");

        // Prepare request body
        ObjectNode requestBody = objectMapper.createObjectNode();
        requestBody.put("model", model);
        requestBody.put("temperature", temperature);
        requestBody.put("max_tokens", maxTokens);

        ArrayNode messages = requestBody.putArray("messages");
        ObjectNode userMsg = messages.addObject();
        userMsg.put("role", "user");
        userMsg.put("content", message);

        HttpEntity<String> request = new HttpEntity<>(
            objectMapper.writeValueAsString(requestBody),
            headers
        );

        // Call the API
        String url = baseUrl + "/chat/completions";
        log.info("Calling OpenRouter API at: {}", url);

        String response = restTemplate.postForObject(url, request, String.class);

        // Parse response
        JsonNode responseJson = objectMapper.readTree(response);
        return responseJson.path("choices").get(0).path("message").path("content").asText();
    }
}
