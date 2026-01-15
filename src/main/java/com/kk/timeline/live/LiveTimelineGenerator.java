package com.kk.timeline.live;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.kk.timeline.domain.CM;
import com.kk.timeline.domain.EM;
import com.kk.timeline.domain.SM;
import com.kk.timeline.service.TimelineService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Generates live timeline data (EMs, SMs, CMs) and streams events via SSE.
 * Uses compressed time with configurable speed multiplier.
 */
@Service
@Slf4j
public class LiveTimelineGenerator {

    private final TimelineService timelineService;
    private final ObjectMapper objectMapper;
    private final List<SseEmitter> emitters = new CopyOnWriteArrayList<>();
    private final ScheduledExecutorService scheduler = Executors.newSingleThreadScheduledExecutor();
    private final Random random = new Random();

    // Generation state
    private volatile boolean running = false;
    private volatile double speedMultiplier = 10.0;
    private final AtomicInteger generatedEMCount = new AtomicInteger(0);
    private final List<Long> liveGeneratedEMIds = new CopyOnWriteArrayList<>();

    // Current generation context
    private volatile EM currentEM;
    private volatile SM currentSM;
    private volatile CM currentCM;
    private volatile Instant simulatedTime;
    private volatile int smCountForCurrentEM;
    private volatile int currentSMIndex;
    private volatile ScheduledFuture<?> currentTask;

    // Configuration
    private static final int MIN_SM_DURATION_MINUTES = 5;
    private static final int MAX_SM_DURATION_MINUTES = 12;
    private static final int MIN_SMS_PER_EM = 3;
    private static final int MAX_SMS_PER_EM = 4;
    private static final double CM_PROBABILITY = 0.7; // 70% chance to create CM
    private static final double CM_EXTEND_PROBABILITY = 0.3; // 30% chance CM extends beyond SM

    public LiveTimelineGenerator(TimelineService timelineService, ObjectMapper objectMapper) {
        this.timelineService = timelineService;
        this.objectMapper = objectMapper;
    }

    /**
     * Subscribe to the live event stream.
     */
    public SseEmitter subscribe() {
        SseEmitter emitter = new SseEmitter(Long.MAX_VALUE);

        emitter.onCompletion(() -> {
            log.debug("SSE emitter completed");
            emitters.remove(emitter);
        });
        emitter.onTimeout(() -> {
            log.debug("SSE emitter timed out");
            emitters.remove(emitter);
        });
        emitter.onError(e -> {
            log.debug("SSE emitter error: {}", e.getMessage());
            emitters.remove(emitter);
        });

        emitters.add(emitter);
        log.info("New SSE subscriber connected. Total subscribers: {}", emitters.size());

        // Send current status to new subscriber
        sendEvent(emitter, LiveEvent.generationStarted(speedMultiplier));

        return emitter;
    }

    /**
     * Start live data generation.
     */
    public synchronized LiveStatus start() {
        if (running) {
            log.info("Generator already running");
            return getStatus();
        }

        running = true;
        log.info("Starting live timeline generation at {}x speed", speedMultiplier);

        // Initialize simulated time to now
        simulatedTime = Instant.now();

        // Broadcast start event
        broadcastEvent(LiveEvent.generationStarted(speedMultiplier));

        // Start the generation cycle
        scheduleNextAction(this::startNewEM, 0);

        return getStatus();
    }

    /**
     * Stop live data generation.
     */
    public synchronized LiveStatus stop() {
        if (!running) {
            log.info("Generator already stopped");
            return getStatus();
        }

        running = false;
        log.info("Stopping live timeline generation");

        // Cancel any scheduled task
        if (currentTask != null) {
            currentTask.cancel(false);
            currentTask = null;
        }

        // Finalize any in-progress entities
        finalizeCurrentEntities();

        // Broadcast stop event
        broadcastEvent(LiveEvent.generationStopped());

        return getStatus();
    }

    /**
     * Reset: stop generation and delete all live-generated data.
     */
    public synchronized LiveStatus reset() {
        // Stop if running
        if (running) {
            stop();
        }

        log.info("Resetting live-generated data ({} EMs)", liveGeneratedEMIds.size());

        // Delete all live-generated EMs (cascade deletes SMs/CMs)
        for (Long emId : new ArrayList<>(liveGeneratedEMIds)) {
            try {
                timelineService.deleteEM(emId);
                log.debug("Deleted live-generated EM: {}", emId);
            } catch (Exception e) {
                log.warn("Failed to delete EM {}: {}", emId, e.getMessage());
            }
        }

        // Clear state
        liveGeneratedEMIds.clear();
        generatedEMCount.set(0);
        currentEM = null;
        currentSM = null;
        currentCM = null;

        // Broadcast reset event
        broadcastEvent(LiveEvent.generationReset());

        return getStatus();
    }

    /**
     * Set the speed multiplier for compressed time.
     */
    public synchronized void setSpeedMultiplier(double multiplier) {
        if (multiplier < 1.0 || multiplier > 100.0) {
            throw new IllegalArgumentException("Speed multiplier must be between 1 and 100");
        }
        this.speedMultiplier = multiplier;
        log.info("Speed multiplier set to {}x", multiplier);
    }

    /**
     * Get current generation status.
     */
    public LiveStatus getStatus() {
        return new LiveStatus(
            running,
            speedMultiplier,
            generatedEMCount.get(),
            currentEM != null ? currentEM.getId() : null,
            currentSM != null ? currentSM.getId() : null,
            currentCM != null ? currentCM.getId() : null
        );
    }

    // ============ Generation Logic ============

    private void startNewEM() {
        if (!running) return;

        // Find next available EM name
        int nextEMNumber = findNextEMNumber();
        String emName = "E" + nextEMNumber;

        log.info("Starting new EM: {}", emName);

        // Create EM with only start time (no end time yet)
        currentEM = timelineService.createEM(emName, simulatedTime, null);
        liveGeneratedEMIds.add(currentEM.getId());
        generatedEMCount.incrementAndGet();

        // Broadcast EM created
        broadcastEvent(LiveEvent.emCreated(currentEM));

        // Plan SMs for this EM
        smCountForCurrentEM = MIN_SMS_PER_EM + random.nextInt(MAX_SMS_PER_EM - MIN_SMS_PER_EM + 1);
        currentSMIndex = 0;

        // Start first SM immediately
        scheduleNextAction(this::startNewSM, 0);
    }

    private void startNewSM() {
        if (!running || currentEM == null) return;

        currentSMIndex++;
        int smNumber = findNextSMNumber();
        String smName = "SM" + smNumber;

        // Calculate SM duration (5-12 minutes simulated)
        int durationMinutes = MIN_SM_DURATION_MINUTES +
            random.nextInt(MAX_SM_DURATION_MINUTES - MIN_SM_DURATION_MINUTES + 1);
        long durationSeconds = durationMinutes * 60L + random.nextInt(60);

        Instant smStartTime = simulatedTime;
        Instant smEndTime = smStartTime.plus(durationSeconds, ChronoUnit.SECONDS);

        log.info("Starting SM: {} [{} - {}] ({}m {}s)",
            smName, smStartTime, smEndTime, durationMinutes, durationSeconds % 60);

        // Create SM
        currentSM = timelineService.createSM(currentEM.getId(), smName, smStartTime, smEndTime);

        // Broadcast SM created
        broadcastEvent(LiveEvent.smCreated(currentSM));

        // Decide if we should create a CM
        boolean shouldCreateCM = currentSMIndex > 1 && random.nextDouble() < CM_PROBABILITY;

        if (shouldCreateCM) {
            // Schedule CM creation after a short delay
            long delayMs = calculateRealDelay(30 + random.nextInt(31)); // 30-60 simulated seconds
            scheduleNextAction(this::startNewCM, delayMs);
        } else {
            // No CM, just wait for SM to complete
            long delayMs = calculateRealDelay(durationSeconds);
            scheduleNextAction(this::endCurrentSM, delayMs);
        }
    }

    private void startNewCM() {
        if (!running || currentSM == null) return;

        int cmNumber = findNextCMNumber();
        String cmName = "CM" + cmNumber;

        // CM starts at current simulated time
        Instant cmStartTime = simulatedTime;

        // CM duration: 60-80% of remaining SM time
        long remainingSmSeconds = ChronoUnit.SECONDS.between(cmStartTime, currentSM.getEndTime());
        double cmPercentage = 0.6 + random.nextDouble() * 0.2;
        long cmDurationSeconds = (long) (remainingSmSeconds * cmPercentage);

        // May extend beyond SM
        Instant cmEndTime;
        if (random.nextDouble() < CM_EXTEND_PROBABILITY) {
            long extensionSeconds = random.nextInt(120);
            cmEndTime = cmStartTime.plus(cmDurationSeconds + extensionSeconds, ChronoUnit.SECONDS);
            log.info("CM {} will extend {} seconds beyond SM", cmName, extensionSeconds);
        } else {
            cmEndTime = cmStartTime.plus(cmDurationSeconds, ChronoUnit.SECONDS);
            // Ensure CM doesn't exceed SM end
            if (cmEndTime.isAfter(currentSM.getEndTime())) {
                cmEndTime = currentSM.getEndTime().minus(5, ChronoUnit.SECONDS);
            }
        }

        log.info("Starting CM: {} [{} - {}]", cmName, cmStartTime, cmEndTime);

        // Create CM
        currentCM = timelineService.createCM(currentSM.getId(), cmName, cmStartTime, cmEndTime);

        // Broadcast CM created
        broadcastEvent(LiveEvent.cmCreated(currentCM));

        // Schedule CM end (or SM end if CM ends after SM)
        long cmDurationMs = calculateRealDelay(ChronoUnit.SECONDS.between(cmStartTime, cmEndTime));
        long smRemainingMs = calculateRealDelay(ChronoUnit.SECONDS.between(cmStartTime, currentSM.getEndTime()));

        if (cmDurationMs < smRemainingMs) {
            // CM ends before SM
            scheduleNextAction(() -> {
                endCurrentCM();
                // Wait for remaining SM time
                long remainingMs = smRemainingMs - cmDurationMs;
                scheduleNextAction(this::endCurrentSM, remainingMs);
            }, cmDurationMs);
        } else {
            // SM ends before or with CM
            scheduleNextAction(() -> {
                endCurrentSM();
                // If CM extends beyond, schedule its end
                if (cmDurationMs > smRemainingMs) {
                    long remainingMs = cmDurationMs - smRemainingMs;
                    scheduleNextAction(this::endCurrentCM, remainingMs);
                } else {
                    endCurrentCM();
                }
            }, smRemainingMs);
        }
    }

    private void endCurrentCM() {
        if (currentCM == null) return;

        log.info("Ending CM: {}", currentCM.getName());

        // Update simulated time
        simulatedTime = currentCM.getEndTime();

        // CM is already complete (endTime was set at creation)
        // Just broadcast update for any UI animations
        broadcastEvent(LiveEvent.cmUpdated(currentCM));

        currentCM = null;
    }

    private void endCurrentSM() {
        if (!running || currentSM == null) return;

        log.info("Ending SM: {}", currentSM.getName());

        // Update simulated time
        simulatedTime = currentSM.getEndTime();

        // Broadcast SM updated (completed)
        broadcastEvent(LiveEvent.smUpdated(currentSM));

        currentSM = null;

        // Check if we need more SMs for this EM
        if (currentSMIndex < smCountForCurrentEM) {
            // Start next SM immediately
            scheduleNextAction(this::startNewSM, 0);
        } else {
            // All SMs done, end the EM
            scheduleNextAction(this::endCurrentEM, 0);
        }
    }

    private void endCurrentEM() {
        if (!running || currentEM == null) return;

        log.info("Ending EM: {} (had {} SMs)", currentEM.getName(), smCountForCurrentEM);

        // Update EM's end time (TimelineService recalculates from SMs)
        currentEM = timelineService.updateEM(currentEM.getId(), null, null, simulatedTime);

        // Broadcast EM updated
        broadcastEvent(LiveEvent.emUpdated(currentEM));

        currentEM = null;
        currentSM = null;
        currentCM = null;

        // Start next EM after a short pause
        long pauseMs = calculateRealDelay(60); // 60 simulated seconds between EMs
        scheduleNextAction(this::startNewEM, pauseMs);
    }

    private void finalizeCurrentEntities() {
        // Finalize any in-progress entities when stopping
        if (currentCM != null) {
            log.info("Finalizing CM: {}", currentCM.getName());
            currentCM = null;
        }

        if (currentSM != null) {
            log.info("Finalizing SM: {}", currentSM.getName());
            currentSM = null;
        }

        if (currentEM != null) {
            log.info("Finalizing EM: {}", currentEM.getName());
            // Update EM end time to current simulated time
            try {
                currentEM = timelineService.updateEM(currentEM.getId(), null, null, simulatedTime);
                broadcastEvent(LiveEvent.emUpdated(currentEM));
            } catch (Exception e) {
                log.warn("Failed to finalize EM: {}", e.getMessage());
            }
            currentEM = null;
        }
    }

    // ============ Utility Methods ============

    private int findNextEMNumber() {
        // Find highest existing EM number and increment
        List<EM> ems = timelineService.getAllEMs();
        int maxNumber = 0;
        for (EM em : ems) {
            String name = em.getName();
            if (name.startsWith("E")) {
                try {
                    int num = Integer.parseInt(name.substring(1));
                    maxNumber = Math.max(maxNumber, num);
                } catch (NumberFormatException ignored) {}
            }
        }
        return maxNumber + 1;
    }

    private int findNextSMNumber() {
        List<SM> sms = timelineService.getAllSMs();
        int maxNumber = 0;
        for (SM sm : sms) {
            String name = sm.getName();
            if (name.startsWith("SM")) {
                try {
                    int num = Integer.parseInt(name.substring(2));
                    maxNumber = Math.max(maxNumber, num);
                } catch (NumberFormatException ignored) {}
            }
        }
        return maxNumber + 1;
    }

    private int findNextCMNumber() {
        List<CM> cms = timelineService.getAllCMs();
        int maxNumber = 0;
        for (CM cm : cms) {
            String name = cm.getName();
            if (name.startsWith("CM")) {
                try {
                    int num = Integer.parseInt(name.substring(2));
                    maxNumber = Math.max(maxNumber, num);
                } catch (NumberFormatException ignored) {}
            }
        }
        return maxNumber + 1;
    }

    private long calculateRealDelay(long simulatedSeconds) {
        // Convert simulated seconds to real milliseconds based on speed multiplier
        return (long) ((simulatedSeconds * 1000) / speedMultiplier);
    }

    private void scheduleNextAction(Runnable action, long delayMs) {
        if (!running) return;

        currentTask = scheduler.schedule(() -> {
            try {
                action.run();
            } catch (Exception e) {
                log.error("Error in generation task: {}", e.getMessage(), e);
            }
        }, delayMs, TimeUnit.MILLISECONDS);
    }

    // ============ Event Broadcasting ============

    private void broadcastEvent(LiveEvent event) {
        List<SseEmitter> deadEmitters = new ArrayList<>();

        for (SseEmitter emitter : emitters) {
            try {
                sendEvent(emitter, event);
            } catch (Exception e) {
                log.debug("Failed to send event to emitter: {}", e.getMessage());
                deadEmitters.add(emitter);
            }
        }

        emitters.removeAll(deadEmitters);
    }

    private void sendEvent(SseEmitter emitter, LiveEvent event) {
        try {
            String json = objectMapper.writeValueAsString(event);
            emitter.send(SseEmitter.event().data(json));
        } catch (IOException e) {
            throw new RuntimeException("Failed to send SSE event", e);
        }
    }
}
