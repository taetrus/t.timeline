package com.kk.timeline.ai;

import com.kk.timeline.domain.CM;
import com.kk.timeline.domain.E;
import com.kk.timeline.domain.SM;

import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * DTOs for AI tool responses with explicit UTC string formatting.
 * This ensures timestamps are always displayed in UTC regardless of JVM timezone.
 */
public class AIResponseDTO {

    private static final DateTimeFormatter UTC_FORMATTER =
        DateTimeFormatter.ISO_INSTANT.withZone(ZoneOffset.UTC);

    private static String formatUtc(Instant instant) {
        return instant != null ? UTC_FORMATTER.format(instant) : null;
    }

    public record EntityDTO(
        Long id,
        String name,
        String startTime,
        String endTime
    ) {
        public static EntityDTO from(E entity) {
            return new EntityDTO(
                entity.getId(),
                entity.getName(),
                formatUtc(entity.getStartTime()),
                formatUtc(entity.getEndTime())
            );
        }

        public static List<EntityDTO> fromList(List<E> entities) {
            return entities.stream().map(EntityDTO::from).toList();
        }
    }

    public record StateMachineDTO(
        Long id,
        Long entityId,
        String name,
        String startTime,
        String endTime
    ) {
        public static StateMachineDTO from(SM sm) {
            return new StateMachineDTO(
                sm.getId(),
                sm.getEId(),
                sm.getName(),
                formatUtc(sm.getStartTime()),
                formatUtc(sm.getEndTime())
            );
        }

        public static List<StateMachineDTO> fromList(List<SM> sms) {
            return sms.stream().map(StateMachineDTO::from).toList();
        }
    }

    public record ConcurrentModeDTO(
        Long id,
        Long stateMachineId,
        String name,
        String startTime,
        String endTime
    ) {
        public static ConcurrentModeDTO from(CM cm) {
            return new ConcurrentModeDTO(
                cm.getId(),
                cm.getSmId(),
                cm.getName(),
                formatUtc(cm.getStartTime()),
                formatUtc(cm.getEndTime())
            );
        }

        public static List<ConcurrentModeDTO> fromList(List<CM> cms) {
            return cms.stream().map(ConcurrentModeDTO::from).toList();
        }
    }
}
