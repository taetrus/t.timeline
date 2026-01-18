package com.kk.timeline.service;

import com.kk.timeline.dto.ModelDTO.AvailableModel;
import com.kk.timeline.dto.ModelDTO.ModelInfo;
import com.kk.timeline.dto.ModelDTO.ModelStatus;
import com.kk.timeline.dto.ModelDTO.ModelsResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.ResponseEntity;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.locks.ReentrantReadWriteLock;

/**
 * Service for managing AI model selection.
 * Fetches available models from the provider API, filters them based on provider type,
 * and maintains the current model selection.
 */
@Service
@Slf4j
public class ModelService {

    private final RestTemplate restTemplate;
    private final ReentrantReadWriteLock lock = new ReentrantReadWriteLock();

    // Configuration
    @Value("${spring.ai.openai.base-url}")
    private String baseUrl;

    @Value("${spring.ai.openai.api-key}")
    private String apiKey;

    @Value("${spring.ai.openai.chat.options.model}")
    private String configuredModel;

    @Value("${app.openrouter.enabled:true}")
    private boolean isOpenRouter;

    @Value("${app.openrouter.referer:}")
    private String referer;

    @Value("${app.openrouter.title:}")
    private String title;

    // Runtime state
    private volatile String currentModel;
    private volatile List<AvailableModel> cachedModels;
    private volatile Instant cacheExpiry;

    private static final long CACHE_TTL_MINUTES = 5;

    public ModelService(RestTemplate restTemplate) {
        this.restTemplate = restTemplate;
    }

    /**
     * Initialize current model from configuration.
     */
    @jakarta.annotation.PostConstruct
    public void init() {
        this.currentModel = configuredModel;
        log.info("ModelService initialized with model: {}, provider: {}",
            currentModel, isOpenRouter ? "openrouter" : "lmstudio");
    }

    /**
     * Get the current model ID.
     */
    public String getCurrentModel() {
        lock.readLock().lock();
        try {
            return currentModel;
        } finally {
            lock.readLock().unlock();
        }
    }

    /**
     * Set the current model ID.
     * @param modelId The model ID to set
     * @throws IllegalArgumentException if modelId is null/blank or not in available models
     */
    public void setCurrentModel(String modelId) {
        if (modelId == null || modelId.isBlank()) {
            throw new IllegalArgumentException("Model ID cannot be null or blank");
        }

        // Validate model exists in available models
        List<AvailableModel> available = getAvailableModels();
        boolean found = available.stream().anyMatch(m -> m.id().equals(modelId));

        if (!found) {
            log.warn("Model '{}' not found in available models, allowing anyway (might be new)", modelId);
        }

        lock.writeLock().lock();
        try {
            String oldModel = this.currentModel;
            this.currentModel = modelId;
            log.info("Changed model from '{}' to '{}'", oldModel, modelId);
        } finally {
            lock.writeLock().unlock();
        }
    }

    /**
     * Get the current provider name.
     */
    public String getProvider() {
        return isOpenRouter ? "openrouter" : "lmstudio";
    }

    /**
     * Get list of available models (cached for 5 minutes).
     */
    public List<AvailableModel> getAvailableModels() {
        lock.readLock().lock();
        try {
            if (cachedModels != null && cacheExpiry != null && Instant.now().isBefore(cacheExpiry)) {
                return cachedModels;
            }
        } finally {
            lock.readLock().unlock();
        }

        return refreshModelsCache();
    }

    /**
     * Get full model status (current model + provider + available models).
     */
    public ModelStatus getStatus() {
        return new ModelStatus(
            getCurrentModel(),
            getProvider(),
            getAvailableModels()
        );
    }

    /**
     * Force refresh the models cache.
     */
    public List<AvailableModel> refreshModelsCache() {
        lock.writeLock().lock();
        try {
            log.info("Fetching models from {} (provider: {})", baseUrl, getProvider());

            List<AvailableModel> models = fetchModelsFromApi();

            this.cachedModels = models;
            this.cacheExpiry = Instant.now().plusSeconds(CACHE_TTL_MINUTES * 60);

            log.info("Cached {} available models", models.size());
            return models;

        } catch (Exception e) {
            log.error("Failed to fetch models from API: {}", e.getMessage());
            // Return cached models if available, otherwise empty list
            return Objects.requireNonNullElseGet(cachedModels, List::of);
        } finally {
            lock.writeLock().unlock();
        }
    }

    /**
     * Invalidate the cache (next getAvailableModels will fetch fresh data).
     */
    public void invalidateCache() {
        lock.writeLock().lock();
        try {
            this.cacheExpiry = Instant.EPOCH;
            log.info("Model cache invalidated");
        } finally {
            lock.writeLock().unlock();
        }
    }

    /**
     * Scheduled cache refresh every 5 minutes.
     */
    @Scheduled(fixedRate = 300000) // 5 minutes
    public void scheduledCacheRefresh() {
        // Only refresh if cache is expired or about to expire
        lock.readLock().lock();
        try {
            if (cacheExpiry != null && Instant.now().isAfter(cacheExpiry.minusSeconds(60))) {
                log.debug("Scheduled cache refresh triggered");
                refreshModelsCache();
            }
        } finally {
            lock.readLock().unlock();
        }
    }

    /**
     * Fetch models from the provider API.
     */
    private List<AvailableModel> fetchModelsFromApi() {
        String modelsUrl = baseUrl + "/v1/models";

        HttpHeaders headers = new HttpHeaders();
        headers.set("Authorization", "Bearer " + apiKey);

        // Add OpenRouter-specific headers if needed
        if (isOpenRouter) {
            if (referer != null && !referer.isBlank()) {
                headers.set("HTTP-Referer", referer);
            }
            if (title != null && !title.isBlank()) {
                headers.set("X-Title", title);
            }
        }

        HttpEntity<Void> entity = new HttpEntity<>(headers);

        try {
            ResponseEntity<ModelsResponse> response = restTemplate.exchange(
                modelsUrl,
                HttpMethod.GET,
                entity,
                ModelsResponse.class
            );

            if (response.getBody() == null || response.getBody().data() == null) {
                log.warn("Empty response from models API");
                return List.of();
            }

            List<ModelInfo> allModels = response.getBody().data();
            log.debug("Received {} models from API", allModels.size());

            return filterModels(allModels);

        } catch (Exception e) {
            log.error("Error fetching models from {}: {}", modelsUrl, e.getMessage());
            throw e;
        }
    }

    /**
     * Filter models based on provider type.
     * OpenRouter: Only free models that support tools
     * LMStudio: All models (local, assume tool support)
     */
    private List<AvailableModel> filterModels(List<ModelInfo> models) {
        List<AvailableModel> result = new ArrayList<>();

        for (ModelInfo model : models) {
            if (isOpenRouter) {
                // OpenRouter: filter for free + tool-capable models
                if (model.isFree() && model.supportsTools()) {
                    result.add(AvailableModel.from(model));
                }
            } else {
                // LMStudio: include all models (local models)
                result.add(AvailableModel.fromLMStudio(model));
            }
        }

        // Sort by name for consistent display
        result.sort((a, b) -> a.name().compareToIgnoreCase(b.name()));

        log.info("Filtered to {} {} models", result.size(), isOpenRouter ? "free+tool-capable" : "local");
        return result;
    }
}
