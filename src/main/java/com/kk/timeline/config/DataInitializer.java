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

        // Create base time
        Instant baseTime = Instant.parse("2024-01-01T00:00:00Z");

        // Create Entity 1
        E entity1 = eRepository.save(new E("E1"));
        log.info("Created entity: {}", entity1);

        // Create SMs for E1
        // SM1: Day 0-5 (5 days)
        SM sm1 = smRepository.save(new SM(
            entity1.getId(),
            baseTime,
            baseTime.plus(5, ChronoUnit.DAYS),
            "SM1"
        ));
        log.info("Created SM: {}", sm1);

        // SM2: Day 5-12 (7 days)
        SM sm2 = smRepository.save(new SM(
            entity1.getId(),
            baseTime.plus(5, ChronoUnit.DAYS),
            baseTime.plus(12, ChronoUnit.DAYS),
            "SM2"
        ));
        log.info("Created SM: {}", sm2);

        // SM3: Day 12-18 (6 days)
        SM sm3 = smRepository.save(new SM(
            entity1.getId(),
            baseTime.plus(12, ChronoUnit.DAYS),
            baseTime.plus(18, ChronoUnit.DAYS),
            "SM3"
        ));
        log.info("Created SM: {}", sm3);

        // Create CMs
        // CM1: Inside SM2, from day 6-11 (5 days within SM2)
        CM cm1 = cmRepository.save(new CM(
            sm2.getId(),
            baseTime.plus(6, ChronoUnit.DAYS),
            baseTime.plus(11, ChronoUnit.DAYS),
            "CM1"
        ));
        log.info("Created CM: {}", cm1);

        // CM2: Inside SM3, from day 13-17 (4 days within SM3)
        CM cm2 = cmRepository.save(new CM(
            sm3.getId(),
            baseTime.plus(13, ChronoUnit.DAYS),
            baseTime.plus(17, ChronoUnit.DAYS),
            "CM2"
        ));
        log.info("Created CM: {}", cm2);

        // Create Entity 2
        E entity2 = eRepository.save(new E("E2"));
        log.info("Created entity: {}", entity2);

        // Create SMs for E2
        // SM4: Day 2-8 (6 days)
        SM sm4 = smRepository.save(new SM(
            entity2.getId(),
            baseTime.plus(2, ChronoUnit.DAYS),
            baseTime.plus(8, ChronoUnit.DAYS),
            "SM4"
        ));
        log.info("Created SM: {}", sm4);

        // SM5: Day 8-15 (7 days)
        SM sm5 = smRepository.save(new SM(
            entity2.getId(),
            baseTime.plus(8, ChronoUnit.DAYS),
            baseTime.plus(15, ChronoUnit.DAYS),
            "SM5"
        ));
        log.info("Created SM: {}", sm5);

        // Create CMs for E2
        // CM3: Inside SM4, from day 3-7 (4 days within SM4)
        CM cm3 = cmRepository.save(new CM(
            sm4.getId(),
            baseTime.plus(3, ChronoUnit.DAYS),
            baseTime.plus(7, ChronoUnit.DAYS),
            "CM3"
        ));
        log.info("Created CM: {}", cm3);

        // CM4: Inside SM5, from day 10-14 (4 days within SM5)
        CM cm4 = cmRepository.save(new CM(
            sm5.getId(),
            baseTime.plus(10, ChronoUnit.DAYS),
            baseTime.plus(14, ChronoUnit.DAYS),
            "CM4"
        ));
        log.info("Created CM: {}", cm4);

        log.info("Test data initialization complete!");
        log.info("Summary:");
        log.info("  - Entities: 2 (E1, E2)");
        log.info("  - State Machines: 5 (SM1-SM5)");
        log.info("  - Concurrent Modes: 4 (CM1-CM4)");
        log.info("\nTimeline for E1:");
        log.info("  SM1: [2024-01-01T00:00:00Z, 2024-01-06T00:00:00Z)");
        log.info("  SM2: [2024-01-06T00:00:00Z, 2024-01-13T00:00:00Z)");
        log.info("    CM1: [2024-01-07T00:00:00Z, 2024-01-12T00:00:00Z)");
        log.info("  SM3: [2024-01-13T00:00:00Z, 2024-01-19T00:00:00Z)");
        log.info("    CM2: [2024-01-14T00:00:00Z, 2024-01-18T00:00:00Z)");
        log.info("\nTimeline for E2:");
        log.info("  SM4: [2024-01-03T00:00:00Z, 2024-01-09T00:00:00Z)");
        log.info("    CM3: [2024-01-04T00:00:00Z, 2024-01-08T00:00:00Z)");
        log.info("  SM5: [2024-01-09T00:00:00Z, 2024-01-16T00:00:00Z)");
        log.info("    CM4: [2024-01-11T00:00:00Z, 2024-01-15T00:00:00Z)");
    }
}
