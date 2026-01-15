package com.kk.timeline.live;

import com.fasterxml.jackson.annotation.JsonInclude;

/**
 * Event published to SSE clients during live timeline generation.
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record LiveEvent(
    String type,
    Object data
) {
    // Event type constants
    public static final String EM_CREATED = "EM_CREATED";
    public static final String EM_UPDATED = "EM_UPDATED";
    public static final String SM_CREATED = "SM_CREATED";
    public static final String SM_UPDATED = "SM_UPDATED";
    public static final String CM_CREATED = "CM_CREATED";
    public static final String CM_UPDATED = "CM_UPDATED";
    public static final String GENERATION_STARTED = "GENERATION_STARTED";
    public static final String GENERATION_STOPPED = "GENERATION_STOPPED";
    public static final String GENERATION_RESET = "GENERATION_RESET";

    public static LiveEvent emCreated(Object em) {
        return new LiveEvent(EM_CREATED, em);
    }

    public static LiveEvent emUpdated(Object em) {
        return new LiveEvent(EM_UPDATED, em);
    }

    public static LiveEvent smCreated(Object sm) {
        return new LiveEvent(SM_CREATED, sm);
    }

    public static LiveEvent smUpdated(Object sm) {
        return new LiveEvent(SM_UPDATED, sm);
    }

    public static LiveEvent cmCreated(Object cm) {
        return new LiveEvent(CM_CREATED, cm);
    }

    public static LiveEvent cmUpdated(Object cm) {
        return new LiveEvent(CM_UPDATED, cm);
    }

    public static LiveEvent generationStarted(double speedMultiplier) {
        return new LiveEvent(GENERATION_STARTED, new SpeedData(speedMultiplier));
    }

    public static LiveEvent generationStopped() {
        return new LiveEvent(GENERATION_STOPPED, null);
    }

    public static LiveEvent generationReset() {
        return new LiveEvent(GENERATION_RESET, null);
    }

    public record SpeedData(double speedMultiplier) {}
}
