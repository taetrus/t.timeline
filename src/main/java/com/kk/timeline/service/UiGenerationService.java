package com.kk.timeline.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.SystemMessage;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.openai.OpenAiChatOptions;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicReference;

@Service
@RequiredArgsConstructor
@Slf4j
public class UiGenerationService {

    private final ChatModel chatModel;

    @Value("${spring.ai.openai.chat.options.model}")
    private String model;

    @Value("${spring.ai.openai.chat.options.temperature:0.7}")
    private Double temperature;

    @Value("${spring.ai.openai.chat.options.max-tokens:800}")
    private Integer maxTokens;

    private final Map<String, UiArtifact> artifacts = new ConcurrentHashMap<>();
    private final AtomicReference<String> latestArtifactId = new AtomicReference<>();

    public UiArtifact generateUi(String promptText) {
        String systemPrompt = """
            You are a UI generator that produces modern React JSX components ready to be rendered in the frontend.
            - Return JSX inside a single component snippet.
            - Do not include imports; assume React and styling are handled externally.
            - Prefer semantic HTML elements and Tailwind-style utility classes for styling hints.
            - Keep responses concise while ensuring the JSX is self-contained.
            """;

        OpenAiChatOptions options = OpenAiChatOptions.builder()
            .model(model)
            .temperature(temperature)
            .maxTokens(maxTokens)
            .build();

        List<Message> messages = List.of(
            new SystemMessage(systemPrompt),
            new UserMessage(promptText)
        );

        Prompt prompt = new Prompt(messages, options);

        try {
            ChatResponse response = chatModel.call(prompt);
            String jsx = response.getResult().getOutput().getText();
            return cacheArtifact(promptText, jsx);
        } catch (Exception e) {
            log.error("Failed to generate UI for prompt: {}", promptText, e);
            return cacheArtifact(promptText, "// UI generation failed: " + e.getMessage());
        }
    }

    public Optional<UiArtifact> getArtifact(String id) {
        return Optional.ofNullable(artifacts.get(id));
    }

    public Optional<UiArtifact> getLatestArtifact() {
        String latestId = latestArtifactId.get();
        if (latestId == null) {
            return Optional.empty();
        }
        return getArtifact(latestId);
    }

    private UiArtifact cacheArtifact(String prompt, String jsx) {
        UiArtifact artifact = new UiArtifact(
            UUID.randomUUID().toString(),
            prompt,
            jsx,
            Instant.now()
        );
        artifacts.put(artifact.id(), artifact);
        latestArtifactId.set(artifact.id());
        return artifact;
    }

    public record UiArtifact(
        String id,
        String prompt,
        String jsx,
        Instant createdAt
    ) {}
}
