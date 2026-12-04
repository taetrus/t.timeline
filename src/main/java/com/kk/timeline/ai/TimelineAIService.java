package com.kk.timeline.ai;

import jakarta.annotation.PostConstruct;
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
import org.springframework.boot.Banner;
import org.springframework.core.io.Resource;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.util.StreamUtils;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.kk.timeline.dto.TimelineConfigDTO;
import com.kk.timeline.service.ModelService;

import java.io.IOException;
import java.net.SocketTimeoutException;
import java.nio.charset.StandardCharsets;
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
    private final ModelService modelService;

    // Config markers
    private static final String CONFIG_START = "CONFIG_START";
    private static final String CONFIG_END = "CONFIG_END";

    // Session storage: sessionId -> ChatSession
    private final Map<String, ChatSession> chatSessions = new ConcurrentHashMap<>();

    // Configuration
    private static final int MAX_HISTORY_MESSAGES = 20; // Max messages per session (user + assistant pairs)
    private static final long SESSION_TTL_MINUTES = 30; // Session expires after 30 minutes of inactivity

    @Value("${spring.ai.openai.chat.options.temperature:0.2}")
    private Double temperature;

    @Value("${spring.ai.openai.chat.options.max-tokens:500}")
    private Integer maxTokens;

    @Value("${app.ai.system-prompt-path:classpath:prompts/system-prompt-openrouter.txt}")
    private Resource systemPromptResource;

    private String systemPrompt;

    @PostConstruct
    public void init() {
        try {
            systemPrompt = StreamUtils.copyToString(systemPromptResource.getInputStream(), StandardCharsets.UTF_8);
            log.info("Loaded system prompt from: {}", systemPromptResource.getDescription());
        } catch (IOException e) {
            log.error("Failed to load system prompt from {}, using fallback", systemPromptResource.getDescription(), e);
            systemPrompt = "You are an AI assistant for a timeline visualization system. Use the available tools to help users.";
        }
    }

    public TimelineAIService(ChatModel chatModel, ToolCallbackProvider toolCallbackProvider,
                              ObjectMapper objectMapper, ModelService modelService) {
        this.chatModel = chatModel;
        this.toolCallbackProvider = toolCallbackProvider;
        this.objectMapper = objectMapper;
        this.modelService = modelService;
    }

    /**
     * Chat with session history support.
     * @param userMessage The user's message
     * @param sessionId Optional session ID. If null or blank, a new session is created.
     * @return The AI response
     */
    public ChatResult chat(String userMessage, String sessionId) {
        try {
            log.info("[TRACE] chat() called with userMessage={}, sessionId={}", userMessage, sessionId);

            // Get or create session
            if (sessionId == null || sessionId.isBlank()) {
                sessionId = UUID.randomUUID().toString();
                log.info("Created new chat session: {}", sessionId);
            }

            log.info("[TRACE] About to get/create ChatSession for sessionId={}", sessionId);
            ChatSession session = chatSessions.computeIfAbsent(sessionId,
                id -> new ChatSession(id, new ArrayList<>(), Instant.now()));
            log.info("[TRACE] ChatSession obtained, messages count={}", session.getMessages().size());

            // Update last access time
            session.updateLastAccess();
            log.info("[TRACE] Updated last access time");

            String currentModel = modelService.getCurrentModel();
            log.info("[TRACE] Current model={}", currentModel);

            log.info("Processing chat message for session {} with model {}: {}",
                sessionId, currentModel, userMessage);

            // Build messages: System + History + Current User Message
            List<Message> messages = new ArrayList<>();
            messages.add(new SystemMessage(systemPrompt));

            // Add conversation history
            messages.addAll(session.getMessages());

            // Add current user message
            UserMessage currentUserMessage = new UserMessage(userMessage);
            messages.add(currentUserMessage);

            // Config tools record their result here, so the UI gets the config as the tool built it
            ConfigCapture configCapture = new ConfigCapture();

            // Configure options with tools
            OpenAiChatOptions options = OpenAiChatOptions.builder()
                .model(modelService.getCurrentModel())
                .temperature(temperature)
                .maxTokens(maxTokens)
                .toolCallbacks(toolCallbackProvider.getToolCallbacks())
                .toolContext(Map.of(ConfigCapture.KEY, configCapture))
                .build();

            // Call the chat model
            Prompt prompt = new Prompt(messages, options);
            ChatResponse chatResponse = chatModel.call(prompt);
            String rawResponse = chatResponse.getResult().getOutput().getText();

            // Strip any CONFIG_START/CONFIG_END block; a config a tool built wins over the model's copy
            ParsedResponse parsed = parseConfigFromResponse(rawResponse);
            TimelineConfigDTO config = configCapture.latest();
            if (config != null) {
                log.info("Config captured from tool for session {}", sessionId);
            } else {
                config = parsed.config();
            }
            String text = parsed.text();
            if (text.isBlank() && config != null) {
                text = "The timeline view is updated.";
            }

            // Store the clean text, so the history does not teach the model to repeat config JSON
            session.addMessage(currentUserMessage);
            session.addMessage(new AssistantMessage(text));

            // Trim history if too long
            session.trimHistory(MAX_HISTORY_MESSAGES);

            log.info("AI response for session {}: {}", sessionId, text);
            if (config != null) {
                log.info("Config for the UI: {}", config);
            }

            return new ChatResult(text, sessionId, config);

        } catch (Exception e) {
            // Check if it's a timeout error (can be wrapped in various exception types)
            Throwable cause = e;
            while (cause != null) {
                if (cause instanceof SocketTimeoutException ||
                    cause.getMessage() != null && cause.getMessage().toLowerCase().contains("timeout")) {
                    log.warn("AI request timed out for session {}", sessionId);
                    return new ChatResult("Request timed out. The AI model took too long to respond. Please try again.", sessionId);
                }
                cause = cause.getCause();
            }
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
     * Remove a CONFIG_START/CONFIG_END block from the response and try to parse it.
     * The block is always removed from the text, also when its JSON does not parse.
     * Handles markdown formatting (bold, code blocks) that AI models may add.
     * This is only a fallback: config tools hand their result over through {@link ConfigCapture}.
     */
    private ParsedResponse parseConfigFromResponse(String response) {
        // Find markers with optional markdown bold formatting (**CONFIG_START** or CONFIG_START)
        java.util.regex.Pattern startPattern = java.util.regex.Pattern.compile("\\*{0,2}CONFIG_START\\*{0,2}");
        java.util.regex.Pattern endPattern = java.util.regex.Pattern.compile("\\*{0,2}CONFIG_END\\*{0,2}");

        java.util.regex.Matcher startMatcher = startPattern.matcher(response);
        java.util.regex.Matcher endMatcher = endPattern.matcher(response);

        if (startMatcher.find() && endMatcher.find()) {
            int startIndex = startMatcher.start();
            int startEnd = startMatcher.end();
            int endIndex = endMatcher.start();
            int endEnd = endMatcher.end();

            if (endIndex > startEnd) {
                String configJson = response.substring(startEnd, endIndex).trim();

                // Strip markdown code block formatting (```json ... ```)
                if (configJson.startsWith("```")) {
                    int firstNewline = configJson.indexOf('\n');
                    if (firstNewline != -1) {
                        configJson = configJson.substring(firstNewline + 1);
                    }
                }
                if (configJson.endsWith("```")) {
                    configJson = configJson.substring(0, configJson.length() - 3);
                }
                configJson = configJson.trim();

                String textBefore = response.substring(0, startIndex).trim();
                String textAfter = response.substring(endEnd).trim();
                // Remove markdown bold markers from the clean text
                String cleanText = String.join("\n", textBefore, textAfter).trim()
                    .replaceAll("\\*{2,}", "");

                try {
                    TimelineConfigDTO config = objectMapper.readValue(configJson, TimelineConfigDTO.class);
                    log.info("Parsed timeline config block from AI response");
                    return new ParsedResponse(cleanText, config);
                } catch (Exception e) {
                    log.warn("Config block in AI response did not parse, removed it from the reply: {}", e.getMessage());
                    log.debug("Config JSON that failed to parse: {}", configJson);
                    return new ParsedResponse(cleanText, null);
                }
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
