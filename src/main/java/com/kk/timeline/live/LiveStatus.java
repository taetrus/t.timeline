package com.kk.timeline.live;

/**
 * Status of the live timeline generator.
 */
public record LiveStatus(
    boolean running,
    double speedMultiplier,
    int generatedEMCount,
    Long currentEMId,
    Long currentSMId,
    Long currentCMId
) {
    public static LiveStatus stopped() {
        return new LiveStatus(false, 10.0, 0, null, null, null);
    }
}
