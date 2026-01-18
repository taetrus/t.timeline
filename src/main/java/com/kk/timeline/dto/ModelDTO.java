package com.kk.timeline.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.List;

/**
 * DTOs for model management API.
 */
public class ModelDTO {

    /**
     * Response wrapper from /v1/models endpoint (OpenAI format).
     */
    @JsonIgnoreProperties(ignoreUnknown = true)
    public record ModelsResponse(
        List<ModelInfo> data
    ) {}

    /**
     * Individual model info from the API.
     * Supports both OpenRouter (with pricing/parameters) and LMStudio (minimal info).
     */
    @JsonIgnoreProperties(ignoreUnknown = true)
    public record ModelInfo(
        String id,
        String name,
        @JsonProperty("created") Long created,
        @JsonProperty("owned_by") String ownedBy,
        Pricing pricing,
        @JsonProperty("supported_parameters") List<String> supportedParameters,
        @JsonProperty("context_length") Integer contextLength
    ) {
        /**
         * Check if model is free (pricing.prompt == "0").
         */
        public boolean isFree() {
            return pricing != null && "0".equals(pricing.prompt());
        }

        /**
         * Check if model supports tools/function calling.
         */
        public boolean supportsTools() {
            return supportedParameters != null && supportedParameters.contains("tools");
        }

        /**
         * Get display name (prefer name field, fallback to id).
         */
        public String displayName() {
            return name != null && !name.isBlank() ? name : id;
        }
    }

    /**
     * Pricing info from OpenRouter.
     */
    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Pricing(
        String prompt,
        String completion,
        String image,
        String request
    ) {}

    /**
     * Simplified model for frontend display.
     */
    public record AvailableModel(
        String id,
        String name,
        boolean isFree,
        boolean supportsTools
    ) {
        public static AvailableModel from(ModelInfo info) {
            return new AvailableModel(
                info.id(),
                info.displayName(),
                info.isFree(),
                info.supportsTools()
            );
        }

        /**
         * Create from LMStudio model (no pricing/parameters info).
         */
        public static AvailableModel fromLMStudio(ModelInfo info) {
            return new AvailableModel(
                info.id(),
                info.displayName(),
                true,  // LMStudio models are free (local)
                true   // Assume tool support (depends on loaded model)
            );
        }
    }

    /**
     * Current model status for frontend.
     */
    public record ModelStatus(
        String currentModel,
        String provider,
        List<AvailableModel> availableModels
    ) {}

    /**
     * Request to change the current model.
     */
    public record ChangeModelRequest(
        String modelId
    ) {}

    /**
     * Response after model change.
     */
    public record ChangeModelResponse(
        String currentModel,
        String provider,
        String message
    ) {}
}
