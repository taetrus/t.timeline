package com.kk.timeline.ai;

import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.SystemMessage;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.openai.OpenAiChatOptions;
import org.springframework.ai.tool.ToolCallbackProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.kk.timeline.dto.TimelineConfigDTO;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

@Service
@Slf4j
public class TimelineAIService {

    private final ChatModel chatModel;
    private final ToolCallbackProvider toolCallbackProvider;
    private final ObjectMapper objectMapper;

    // Config markers
    private static final String CONFIG_START = "CONFIG_START";
    private static final String CONFIG_END = "CONFIG_END";

    // Session storage: sessionId -> ChatSession
    private final Map<String, ChatSession> chatSessions = new ConcurrentHashMap<>();

    // Configuration
    private static final int MAX_HISTORY_MESSAGES = 20; // Max messages per session (user + assistant pairs)
    private static final long SESSION_TTL_MINUTES = 30; // Session expires after 30 minutes of inactivity

    @Value("${spring.ai.openai.chat.options.model}")
    private String model;

    @Value("${spring.ai.openai.chat.options.temperature:0.2}")
    private Double temperature;

    @Value("${spring.ai.openai.chat.options.max-tokens:500}")
    private Integer maxTokens;

    private final String systemPrompt = """
        You are an AI assistant for a timeline visualization system that tracks hierarchical data:

        Data Model:
        - EM: Top-level tracked objects with startTime and endTime (names like E1, E2, E3...)
        - SM: Time-bound intervals belonging to EMs (names like SM1, SM2, SM3...)
          * SMs for an EM are non-overlapping and contiguous
          * Duration: 5-12 minutes typically
          * Format: [startTime, endTime) - inclusive start, exclusive end
        - CM: Time-bound intervals nested within SMs (names like CM1, CM2, CM3...)
          * CMs start at or after parent SM start time
          * CMs may extend beyond parent SM end time
          * Duration: 60-80% of parent SM duration
          * At most one CM active at any instant per SM
          * Format: [startTime, endTime) - inclusive start, exclusive end

        *** CRITICAL NAME LOOKUP RULES ***
        When the user says "E1", "E5", "SM3", "SM10", "CM7" etc., they are referring to the NAME field,
        NOT the database ID. Use the *ByName tools (getEMByName, getSMByName, getCMByName, getSMsForEMByName,
        getCMsForSMByName) to look up items by their name. Only use *ById tools when the user explicitly
        says "id" or "ID".

        Examples:
        - "Show me E5" -> use getEMByName with name="E5"
        - "What SMs are in E1?" -> use getSMsForEMByName with emName="E1"
        - "How long is CM7?" -> use getCMByName with name="CM7"
        - "Get EM with id 3" -> use getEMById with id=3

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
        1. Query timeline data (getAllEMs, getEMByName, getSMByName, getCMByName, getSMsForEMByName, etc.)
        2. Create/update/delete timeline data (createEM, createSM, createCM, updateEM, deleteEM, etc.)
        3. Configure the timeline visualization (configureTimelineDisplay, filterTimelineByEMs,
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

    public TimelineAIService(ChatModel chatModel, ToolCallbackProvider toolCallbackProvider, ObjectMapper objectMapper) {
        this.chatModel = chatModel;
        this.toolCallbackProvider = toolCallbackProvider;
        this.objectMapper = objectMapper;
    }

    /**
     * Chat with session history support.
     * @param userMessage The user's message
     * @param sessionId Optional session ID. If null or blank, a new session is created.
     * @return The AI response
     */
    public ChatResult chat(String userMessage, String sessionId) {
        try {
            // Get or create session
            if (sessionId == null || sessionId.isBlank()) {
                sessionId = UUID.randomUUID().toString();
                log.info("Created new chat session: {}", sessionId);
            }

            ChatSession session = chatSessions.computeIfAbsent(sessionId,
                id -> new ChatSession(id, new ArrayList<>(), Instant.now()));

            // Update last access time
            session.updateLastAccess();

            log.info("Processing chat message for session {}: {}", sessionId, userMessage);

            // Build messages: System + History + Current User Message
            List<Message> messages = new ArrayList<>();
            messages.add(new SystemMessage(systemPrompt));

            // Add conversation history
            messages.addAll(session.getMessages());

            // Add current user message
            UserMessage currentUserMessage = new UserMessage(userMessage);
            messages.add(currentUserMessage);

            // Configure options with tools
            OpenAiChatOptions options = OpenAiChatOptions.builder()
                .model(model)
                .temperature(temperature)
                .maxTokens(maxTokens)
                .toolCallbacks(toolCallbackProvider.getToolCallbacks())
                .build();

            // Call the chat model
            Prompt prompt = new Prompt(messages, options);
            ChatResponse chatResponse = chatModel.call(prompt);
            String rawResponse = chatResponse.getResult().getOutput().getText();

            // Parse config from response if present
            ParsedResponse parsed = parseConfigFromResponse(rawResponse);

            // Store the exchange in history (with original response)
            session.addMessage(currentUserMessage);
            session.addMessage(new AssistantMessage(rawResponse));

            // Trim history if too long
            session.trimHistory(MAX_HISTORY_MESSAGES);

            log.info("AI response for session {}: {}", sessionId, parsed.text());
            if (parsed.config() != null) {
                log.info("Config extracted from response: {}", parsed.config());
            }

            return new ChatResult(parsed.text(), sessionId, parsed.config());

        } catch (Exception e) {
            log.error("Error calling AI model with function calling", e);
            return new ChatResult("I encountered an error processing your request: " + e.getMessage(), sessionId);
        }
    }

    /**
     * Legacy method for backward compatibility (stateless).
     */
    public String chat(String userMessage) {
        return chat(userMessage, null).response();
    }

    /**
     * Clear a specific session's history.
     */
    public void clearSession(String sessionId) {
        if (sessionId != null) {
            chatSessions.remove(sessionId);
            log.info("Cleared chat session: {}", sessionId);
        }
    }

    /**
     * Get session info for debugging.
     */
    public int getSessionMessageCount(String sessionId) {
        ChatSession session = chatSessions.get(sessionId);
        return session != null ? session.getMessages().size() : 0;
    }

    /**
     * Scheduled cleanup of expired sessions (runs every 5 minutes).
     */
    @Scheduled(fixedRate = 300000) // 5 minutes
    public void cleanupExpiredSessions() {
        Instant cutoff = Instant.now().minusSeconds(SESSION_TTL_MINUTES * 60);
        int removed = 0;

        var iterator = chatSessions.entrySet().iterator();
        while (iterator.hasNext()) {
            var entry = iterator.next();
            if (entry.getValue().getLastAccess().isBefore(cutoff)) {
                iterator.remove();
                removed++;
            }
        }

        if (removed > 0) {
            log.info("Cleaned up {} expired chat sessions", removed);
        }
    }

    /**
     * Result record containing response, sessionId, and optional config.
     */
    public record ChatResult(String response, String sessionId, TimelineConfigDTO config) {
        public ChatResult(String response, String sessionId) {
            this(response, sessionId, null);
        }
    }

    /**
     * Parse CONFIG_START/CONFIG_END markers from response and extract config.
     */
    private ParsedResponse parseConfigFromResponse(String response) {
        int startIndex = response.indexOf(CONFIG_START);
        int endIndex = response.indexOf(CONFIG_END);

        if (startIndex != -1 && endIndex != -1 && endIndex > startIndex) {
            String configJson = response.substring(startIndex + CONFIG_START.length(), endIndex).trim();
            String textBefore = response.substring(0, startIndex).trim();
            String textAfter = response.substring(endIndex + CONFIG_END.length()).trim();
            String cleanText = String.join("\n", textBefore, textAfter).trim();

            try {
                TimelineConfigDTO config = objectMapper.readValue(configJson, TimelineConfigDTO.class);
                log.info("Successfully parsed timeline config from AI response");
                return new ParsedResponse(cleanText, config);
            } catch (Exception e) {
                log.warn("Failed to parse config JSON from response: {}", e.getMessage());
                return new ParsedResponse(response, null);
            }
        }

        return new ParsedResponse(response, null);
    }

    private record ParsedResponse(String text, TimelineConfigDTO config) {}

    /**
     * Internal class to hold chat session data.
     */
    private static class ChatSession {
        private final String id;
        private final List<Message> messages;
        private Instant lastAccess;

        public ChatSession(String id, List<Message> messages, Instant lastAccess) {
            this.id = id;
            this.messages = messages;
            this.lastAccess = lastAccess;
        }

        public String getId() {
            return id;
        }

        public List<Message> getMessages() {
            return messages;
        }

        public Instant getLastAccess() {
            return lastAccess;
        }

        public void updateLastAccess() {
            this.lastAccess = Instant.now();
        }

        public void addMessage(Message message) {
            messages.add(message);
        }

        public void trimHistory(int maxMessages) {
            while (messages.size() > maxMessages) {
                messages.remove(0);
            }
        }
    }
}
