package com.kk.timeline.config;

import com.kk.timeline.domain.CM;
import com.kk.timeline.domain.EM;
import com.kk.timeline.domain.SM;
import com.kk.timeline.repository.CMRepository;
import com.kk.timeline.repository.EMRepository;
import com.kk.timeline.repository.SMRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.Random;

/**
 * Initializes test data (8 EMs with SMs and CMs) at startup.
 * Disabled by default - enable with app.data.init-sample-data=true
 */
@Component
@RequiredArgsConstructor
@Slf4j
@ConditionalOnProperty(name = "app.data.init-sample-data", havingValue = "true", matchIfMissing = false)
public class DataInitializer implements CommandLineRunner {

    private final EMRepository emRepository;
    private final SMRepository smRepository;
    private final CMRepository cmRepository;
    private final Random random = new Random(42); // Fixed seed for reproducibility

    @Override
    public void run(String... args) {
        log.info("Initializing test data...");

        // Create base time - use today's date at 10:00:00 UTC for consistent timestamps
        LocalDate today = LocalDate.now(ZoneOffset.UTC);
        Instant baseTime = today.atTime(10, 0, 0).toInstant(ZoneOffset.UTC);

        // Create 8 EMs with similar SM/CM patterns
        for (int i = 1; i <= 8; i++) {
            createEMWithTimeline(i, baseTime);
        }

        log.info("Test data initialization complete!");
        log.info("Summary:");
        log.info("  - EMs: 8 (EM1-EM8)");
        log.info("  - SMs per EM: 3-4");
        log.info("  - CMs per EM: 2-3");
        log.info("  - Total duration per EM: 15-45 minutes");
        log.info("  - SM duration: 5-12 minutes");
        log.info("  - CM duration: 60-80% of parent SM, may extend beyond SM");
    }

    private void createEMWithTimeline(int emNumber, Instant baseTime) {
        // Offset each EM's timeline slightly for variety
        Instant emStart = baseTime.plus(emNumber * 2L, ChronoUnit.MINUTES);

        // Create 3-4 SMs per EM
        int smCount = 3 + (emNumber % 2); // Alternates between 3 and 4 SMs

        // Calculate EM end time first (need to know total duration)
        Instant currentTime = emStart;
        long totalDurationSeconds = 0;
        for (int i = 0; i < smCount; i++) {
            long smDurationMinutes = 5 + ((i + emNumber) % 8);
            long smDurationSeconds = smDurationMinutes * 60 + 30;
            totalDurationSeconds += smDurationSeconds;
        }
        Instant emEnd = emStart.plus(totalDurationSeconds, ChronoUnit.SECONDS);

        // Create EM with time bounds
        EM em = emRepository.save(new EM("EM" + emNumber, emStart, emEnd));
        log.info("Created EM: {} [{} to {}]", em.getName(), emStart, emEnd);

        currentTime = emStart;

        for (int smIndex = 1; smIndex <= smCount; smIndex++) {
            // SM duration: 5-12 minutes
            long smDurationMinutes = 5 + random.nextInt(8); // 5-12 minutes
            long smDurationSeconds = smDurationMinutes * 60 + random.nextInt(60); // Add random seconds

            Instant smStart = currentTime;
            Instant smEnd = smStart.plus(smDurationSeconds, ChronoUnit.SECONDS);

            SM sm = smRepository.save(new SM(
                em.getId(),
                smStart,
                smEnd,
                "SM" + ((emNumber - 1) * 4 + smIndex)
            ));

            String smDurationFormatted = formatDuration(smDurationSeconds);
            log.info("  Created SM: {} [{} to {}] (duration: {})",
                sm.getName(), smStart, smEnd, smDurationFormatted);

            // Add CM to some SMs (skip first SM, add to others)
            if (smIndex > 1 && smDurationMinutes > 6) {
                // CM duration: 60-80% of SM duration
                double cmPercentage = 0.6 + random.nextDouble() * 0.2; // 60-80%
                long cmDurationSeconds = (long) (smDurationSeconds * cmPercentage);

                // CM starts 30-60 seconds after SM starts
                long cmStartOffset = 30 + random.nextInt(31); // 30-60 seconds
                Instant cmStart = smStart.plus(cmStartOffset, ChronoUnit.SECONDS);

                // CM may extend beyond SM end time
                boolean extendsBeyondSM = random.nextBoolean(); // 50% chance
                Instant cmEnd;
                if (extendsBeyondSM && random.nextDouble() < 0.3) { // 30% of CMs extend beyond
                    long extensionSeconds = random.nextInt(120); // 0-120 seconds beyond
                    cmEnd = cmStart.plus(cmDurationSeconds + extensionSeconds, ChronoUnit.SECONDS);
                } else {
                    cmEnd = cmStart.plus(cmDurationSeconds, ChronoUnit.SECONDS);
                    // Ensure CM doesn't exceed SM if not extending
                    if (cmEnd.isAfter(smEnd)) {
                        cmEnd = smEnd.minus(10, ChronoUnit.SECONDS);
                    }
                }

                CM cm = cmRepository.save(new CM(
                    sm.getId(),
                    cmStart,
                    cmEnd,
                    "CM" + ((emNumber - 1) * 3 + smIndex - 1)
                ));

                String cmDurationFormatted = formatDuration(ChronoUnit.SECONDS.between(cmStart, cmEnd));
                String extendInfo = cmEnd.isAfter(smEnd) ? " (extends beyond SM)" : "";
                log.info("    Created CM: {} [{} to {}] (duration: {}){}",
                    cm.getName(), cmStart, cmEnd, cmDurationFormatted, extendInfo);
            }

            currentTime = smEnd;
        }

        // Update EM's actual end time based on last SM
        em.setEndTime(currentTime);
        emRepository.save(em);

        long actualDurationSeconds = ChronoUnit.SECONDS.between(emStart, currentTime);
        String totalDurationFormatted = formatDuration(actualDurationSeconds);
        log.info("  Total duration for {}: {}\n", em.getName(), totalDurationFormatted);
    }

    private String formatDuration(long seconds) {
        long minutes = seconds / 60;
        long secs = seconds % 60;
        if (minutes > 0) {
            return String.format("%dm %ds", minutes, secs);
        } else {
            return String.format("%ds", secs);
        }
    }
}
