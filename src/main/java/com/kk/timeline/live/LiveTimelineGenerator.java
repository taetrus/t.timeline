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
import java.util.Map;
import java.util.Random;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Generates live timeline data (EMs, SMs, CMs) and streams events via SSE.
 * Supports concurrent EM generation with compressed time and configurable speed multiplier.
 */
@Service
@Slf4j
public class LiveTimelineGenerator {

    private final TimelineService timelineService;
    private final ObjectMapper objectMapper;
    private final List<SseEmitter> emitters = new CopyOnWriteArrayList<>();
    private final ScheduledExecutorService scheduler = Executors.newScheduledThreadPool(10);
    private final Random random = new Random();

    // Generation state
    private volatile boolean running = false;
    private volatile double speedMultiplier = 10.0;
    private final AtomicInteger generatedEMCount = new AtomicInteger(0);
    private final List<Long> liveGeneratedEMIds = new CopyOnWriteArrayList<>();

    // Concurrent generation contexts - one per active EM
    private final Map<Long, GenerationContext> activeContexts = new ConcurrentHashMap<>();

    // EM spawning control
    private volatile ScheduledFuture<?> emSpawnerTask;

    // Configuration - FAST for testing (seconds, not minutes)
    private static final int MIN_SM_DURATION_SECONDS = 5;
    private static final int MAX_SM_DURATION_SECONDS = 15;
    private static final int MIN_SMS_PER_EM = 2;
    private static final int MAX_SMS_PER_EM = 4;
    private static final double CM_PROBABILITY = 0.7; // 70% chance to create CM
    private static final double CM_EXTEND_PROBABILITY = 0.3; // 30% chance CM extends beyond SM
    private static final int NEW_EM_INTERVAL_SECONDS = 8; // Start new EM every 8 seconds

    /**
     * Context for tracking generation state of a single EM.
     */
    private static class GenerationContext {
        EM em;
        SM currentSM;
        CM currentCM;
        Instant simulatedTime;
        int totalSMCount;
        int currentSMIndex;
        List<ScheduledFuture<?>> pendingTasks = new CopyOnWriteArrayList<>();

        GenerationContext(EM em, Instant startTime, int smCount) {
            this.em = em;
            this.simulatedTime = startTime;
            this.totalSMCount = smCount;
            this.currentSMIndex = 0;
        }

        void cancelAllTasks() {
            for (ScheduledFuture<?> task : pendingTasks) {
                task.cancel(false);
            }
            pendingTasks.clear();
        }
    }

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
        if (running) {
            sendEvent(emitter, LiveEvent.generationStarted(speedMultiplier));
        }

        return emitter;
    }

    /**
     * Start live data generation with concurrent EMs.
     */
    public synchronized LiveStatus start() {
        if (running) {
            log.info("Generator already running");
            return getStatus();
        }

        running = true;
        log.info("Starting live timeline generation at {}x speed (concurrent mode)", speedMultiplier);

        // Broadcast start event
        broadcastEvent(LiveEvent.generationStarted(speedMultiplier));

        // Start first EM immediately
        startNewEM();

        // Schedule periodic EM spawning for concurrent generation
        long intervalMs = calculateRealDelay(NEW_EM_INTERVAL_SECONDS);
        emSpawnerTask = scheduler.scheduleAtFixedRate(() -> {
            if (running) {
                startNewEM();
            }
        }, intervalMs, intervalMs, TimeUnit.MILLISECONDS);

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

        // Cancel EM spawner
        if (emSpawnerTask != null) {
            emSpawnerTask.cancel(false);
            emSpawnerTask = null;
        }

        // Cancel all active context tasks and finalize
        for (GenerationContext ctx : activeContexts.values()) {
            ctx.cancelAllTasks();
            finalizeContext(ctx);
        }
        activeContexts.clear();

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
        activeContexts.clear();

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
        // Get any active EM/SM/CM for status display
        Long currentEMId = null;
        Long currentSMId = null;
        Long currentCMId = null;

        for (GenerationContext ctx : activeContexts.values()) {
            if (ctx.em != null) currentEMId = ctx.em.getId();
            if (ctx.currentSM != null) currentSMId = ctx.currentSM.getId();
            if (ctx.currentCM != null) currentCMId = ctx.currentCM.getId();
            break; // Just show first active one in status
        }

        return new LiveStatus(
            running,
            speedMultiplier,
            generatedEMCount.get(),
            currentEMId,
            currentSMId,
            currentCMId
        );
    }

    // ============ Generation Logic ============

    private void startNewEM() {
        if (!running) return;

        // Find next available EM name
        int nextEMNumber = findNextEMNumber();
        String emName = "EM" + nextEMNumber;

        // Initialize simulated time to now
        Instant emStartTime = Instant.now();

        log.info("Starting new EM: {} at {}", emName, emStartTime);

        // Create EM with only start time (no end time yet)
        EM em = timelineService.createEM(emName, emStartTime, null);
        liveGeneratedEMIds.add(em.getId());
        generatedEMCount.incrementAndGet();

        // Broadcast EM created
        broadcastEvent(LiveEvent.emCreated(em));

        // Plan SMs for this EM
        int smCount = MIN_SMS_PER_EM + random.nextInt(MAX_SMS_PER_EM - MIN_SMS_PER_EM + 1);

        // Create generation context
        GenerationContext ctx = new GenerationContext(em, emStartTime, smCount);
        activeContexts.put(em.getId(), ctx);

        // Start first SM immediately (same time as EM)
        startNewSM(ctx);
    }

    private void startNewSM(GenerationContext ctx) {
        if (!running || ctx.em == null) return;

        ctx.currentSMIndex++;
        int smNumber = findNextSMNumber();
        String smName = "SM" + smNumber;

        // Calculate SM duration (5-15 seconds for fast testing)
        int durationSeconds = MIN_SM_DURATION_SECONDS +
            random.nextInt(MAX_SM_DURATION_SECONDS - MIN_SM_DURATION_SECONDS + 1);

        Instant smStartTime = ctx.simulatedTime;
        Instant smEndTime = smStartTime.plus(durationSeconds, ChronoUnit.SECONDS);

        log.info("Starting SM: {} for {} [{} - {}] ({}s)",
            smName, ctx.em.getName(), smStartTime, smEndTime, durationSeconds);

        // Create SM
        ctx.currentSM = timelineService.createSM(ctx.em.getId(), smName, smStartTime, smEndTime);

        // Broadcast SM created
        broadcastEvent(LiveEvent.smCreated(ctx.currentSM));

        // Decide if we should create a CM (not on first SM)
        boolean shouldCreateCM = ctx.currentSMIndex > 1 && random.nextDouble() < CM_PROBABILITY;

        if (shouldCreateCM) {
            // Schedule CM creation after a short delay (1-3 seconds)
            int cmDelaySeconds = 1 + random.nextInt(3);
            long delayMs = calculateRealDelay(cmDelaySeconds);
            ScheduledFuture<?> task = scheduler.schedule(() -> startNewCM(ctx), delayMs, TimeUnit.MILLISECONDS);
            ctx.pendingTasks.add(task);
        } else {
            // No CM, schedule SM end
            long delayMs = calculateRealDelay(durationSeconds);
            ScheduledFuture<?> task = scheduler.schedule(() -> endCurrentSM(ctx), delayMs, TimeUnit.MILLISECONDS);
            ctx.pendingTasks.add(task);
        }
    }

    private void startNewCM(GenerationContext ctx) {
        if (!running || ctx.currentSM == null) return;

        int cmNumber = findNextCMNumber();
        String cmName = "CM" + cmNumber;

        // CM starts at current simulated time (a bit after SM started)
        Instant cmStartTime = ctx.currentSM.getStartTime().plus(1 + random.nextInt(3), ChronoUnit.SECONDS);

        // CM duration: 60-80% of remaining SM time
        long remainingSmSeconds = ChronoUnit.SECONDS.between(cmStartTime, ctx.currentSM.getEndTime());
        if (remainingSmSeconds <= 1) {
            // Not enough time for CM, just wait for SM end
            long delayMs = calculateRealDelay(ChronoUnit.SECONDS.between(Instant.now(), ctx.currentSM.getEndTime()));
            ScheduledFuture<?> task = scheduler.schedule(() -> endCurrentSM(ctx), Math.max(0, delayMs), TimeUnit.MILLISECONDS);
            ctx.pendingTasks.add(task);
            return;
        }

        double cmPercentage = 0.6 + random.nextDouble() * 0.2;
        long cmDurationSeconds = Math.max(2, (long) (remainingSmSeconds * cmPercentage));

        // May extend beyond SM
        Instant cmEndTime;
        if (random.nextDouble() < CM_EXTEND_PROBABILITY) {
            int extensionSeconds = 2 + random.nextInt(5);
            cmEndTime = cmStartTime.plus(cmDurationSeconds + extensionSeconds, ChronoUnit.SECONDS);
            log.info("CM {} will extend {} seconds beyond SM", cmName, extensionSeconds);
        } else {
            cmEndTime = cmStartTime.plus(cmDurationSeconds, ChronoUnit.SECONDS);
            // Ensure CM doesn't exceed SM end
            if (cmEndTime.isAfter(ctx.currentSM.getEndTime())) {
                cmEndTime = ctx.currentSM.getEndTime().minus(1, ChronoUnit.SECONDS);
            }
        }

        log.info("Starting CM: {} for {} [{} - {}]", cmName, ctx.currentSM.getName(), cmStartTime, cmEndTime);

        // Create CM
        ctx.currentCM = timelineService.createCM(ctx.currentSM.getId(), cmName, cmStartTime, cmEndTime);

        // Broadcast CM created
        broadcastEvent(LiveEvent.cmCreated(ctx.currentCM));

        // Schedule SM end (which will also handle CM completion)
        long smRemainingMs = calculateRealDelay(ChronoUnit.SECONDS.between(Instant.now(), ctx.currentSM.getEndTime()));
        ScheduledFuture<?> task = scheduler.schedule(() -> {
            endCurrentCM(ctx);
            endCurrentSM(ctx);
        }, Math.max(0, smRemainingMs), TimeUnit.MILLISECONDS);
        ctx.pendingTasks.add(task);
    }

    private void endCurrentCM(GenerationContext ctx) {
        if (ctx.currentCM == null) return;

        log.info("Ending CM: {}", ctx.currentCM.getName());

        // CM is already complete (endTime was set at creation)
        // Broadcast update for UI
        broadcastEvent(LiveEvent.cmUpdated(ctx.currentCM));

        ctx.currentCM = null;
    }

    private void endCurrentSM(GenerationContext ctx) {
        if (!running || ctx.currentSM == null) return;

        log.info("Ending SM: {}", ctx.currentSM.getName());

        // Update simulated time
        ctx.simulatedTime = ctx.currentSM.getEndTime();

        // Broadcast SM updated (completed)
        broadcastEvent(LiveEvent.smUpdated(ctx.currentSM));

        ctx.currentSM = null;

        // Check if we need more SMs for this EM
        if (ctx.currentSMIndex < ctx.totalSMCount) {
            // Start next SM immediately
            startNewSM(ctx);
        } else {
            // All SMs done, end the EM
            endEM(ctx);
        }
    }

    private void endEM(GenerationContext ctx) {
        if (ctx.em == null) return;

        log.info("Ending EM: {} (had {} SMs)", ctx.em.getName(), ctx.totalSMCount);

        // Update EM's end time
        ctx.em = timelineService.updateEM(ctx.em.getId(), null, null, ctx.simulatedTime);

        // Broadcast EM updated
        broadcastEvent(LiveEvent.emUpdated(ctx.em));

        // Remove context from active map
        activeContexts.remove(ctx.em.getId());
    }

    private void finalizeContext(GenerationContext ctx) {
        // Finalize any in-progress entities when stopping
        if (ctx.currentCM != null) {
            log.info("Finalizing CM: {}", ctx.currentCM.getName());
            ctx.currentCM = null;
        }

        if (ctx.currentSM != null) {
            log.info("Finalizing SM: {}", ctx.currentSM.getName());
            ctx.currentSM = null;
        }

        if (ctx.em != null) {
            log.info("Finalizing EM: {}", ctx.em.getName());
            // Update EM end time to current simulated time
            try {
                ctx.em = timelineService.updateEM(ctx.em.getId(), null, null, ctx.simulatedTime);
                broadcastEvent(LiveEvent.emUpdated(ctx.em));
            } catch (Exception e) {
                log.warn("Failed to finalize EM: {}", e.getMessage());
            }
            ctx.em = null;
        }
    }

    // ============ Utility Methods ============

    private synchronized int findNextEMNumber() {
        // Find highest existing EM number and increment
        List<EM> ems = timelineService.getAllEMs();
        int maxNumber = 0;
        for (EM em : ems) {
            String name = em.getName();
            if (name.startsWith("EM")) {
                try {
                    int num = Integer.parseInt(name.substring(2));
                    maxNumber = Math.max(maxNumber, num);
                } catch (NumberFormatException ignored) {}
            }
        }
        return maxNumber + 1;
    }

    private synchronized int findNextSMNumber() {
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

    private synchronized int findNextCMNumber() {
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
