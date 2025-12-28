package com.kk.timeline.config;

import com.kk.timeline.domain.CM;
import com.kk.timeline.domain.E;
import com.kk.timeline.domain.SM;
import com.kk.timeline.repository.CMRepository;
import com.kk.timeline.repository.ERepository;
import com.kk.timeline.repository.SMRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.time.temporal.ChronoUnit;

@Component
@RequiredArgsConstructor
@Slf4j
public class DataInitializer implements CommandLineRunner {

    private final ERepository eRepository;
    private final SMRepository smRepository;
    private final CMRepository cmRepository;

    @Override
    public void run(String... args) {
        log.info("Initializing test data...");

        // Create base time - using current time for more realistic data
        Instant baseTime = Instant.now();

        // Create 8 entities with similar SM/CM patterns
        for (int i = 1; i <= 8; i++) {
            createEntityWithTimeline(i, baseTime);
        }

        log.info("Test data initialization complete!");
        log.info("Summary:");
        log.info("  - Entities: 8 (E1-E8)");
        log.info("  - SMs per entity: 3-4");
        log.info("  - CMs per entity: 2-3");
        log.info("  - Total duration per entity: 15-45 minutes");
    }

    private void createEntityWithTimeline(int entityNumber, Instant baseTime) {
        // Create entity
        E entity = eRepository.save(new E("E" + entityNumber));
        log.info("Created entity: {}", entity);

        // Offset each entity's timeline slightly for variety
        Instant entityStart = baseTime.plus(entityNumber * 2L, ChronoUnit.MINUTES);

        // Create 3-4 SMs per entity
        int smCount = 3 + (entityNumber % 2); // Alternates between 3 and 4 SMs

        Instant currentTime = entityStart;

        for (int smIndex = 1; smIndex <= smCount; smIndex++) {
            // SM duration: 5-12 minutes
            long smDuration = 5 + (entityNumber + smIndex) % 8;
            Instant smStart = currentTime;
            Instant smEnd = smStart.plus(smDuration, ChronoUnit.MINUTES);

            SM sm = smRepository.save(new SM(
                entity.getId(),
                smStart,
                smEnd,
                "SM" + ((entityNumber - 1) * 4 + smIndex)
            ));
            log.info("  Created SM: {} [{} to {}] ({}min)",
                sm.getName(), smStart, smEnd, smDuration);

            // Add CM to some SMs (skip first SM, add to others)
            if (smIndex > 1 && smDuration > 6) {
                // CM duration: 60-80% of SM duration
                long cmDuration = (long) (smDuration * (0.6 + (smIndex % 3) * 0.1));
                Instant cmStart = smStart.plus(1, ChronoUnit.MINUTES);
                Instant cmEnd = cmStart.plus(cmDuration, ChronoUnit.MINUTES);

                CM cm = cmRepository.save(new CM(
                    sm.getId(),
                    cmStart,
                    cmEnd,
                    "CM" + ((entityNumber - 1) * 3 + smIndex - 1)
                ));
                log.info("    Created CM: {} [{} to {}] ({}min)",
                    cm.getName(), cmStart, cmEnd, cmDuration);
            }

            currentTime = smEnd;
        }

        long totalDuration = ChronoUnit.MINUTES.between(entityStart, currentTime);
        log.info("  Total duration for {}: {} minutes\n", entity.getName(), totalDuration);
    }
}
