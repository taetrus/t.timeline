package com.kk.timeline.ai;

import com.kk.timeline.domain.CM;
import com.kk.timeline.domain.EM;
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

    public record EMDTO(
        Long id,
        String name,
        String startTime,
        String endTime
    ) {
        public static EMDTO from(EM em) {
            return new EMDTO(
                em.getId(),
                em.getName(),
                formatUtc(em.getStartTime()),
                formatUtc(em.getEndTime())
            );
        }

        public static List<EMDTO> fromList(List<EM> ems) {
            return ems.stream().map(EMDTO::from).toList();
        }
    }

    public record SMDTO(
        Long id,
        Long emId,
        String name,
        String startTime,
        String endTime
    ) {
        public static SMDTO from(SM sm) {
            return new SMDTO(
                sm.getId(),
                sm.getEmId(),
                sm.getName(),
                formatUtc(sm.getStartTime()),
                formatUtc(sm.getEndTime())
            );
        }

        public static List<SMDTO> fromList(List<SM> sms) {
            return sms.stream().map(SMDTO::from).toList();
        }
    }

    public record CMDTO(
        Long id,
        Long smId,
        String name,
        String startTime,
        String endTime
    ) {
        public static CMDTO from(CM cm) {
            return new CMDTO(
                cm.getId(),
                cm.getSmId(),
                cm.getName(),
                formatUtc(cm.getStartTime()),
                formatUtc(cm.getEndTime())
            );
        }

        public static List<CMDTO> fromList(List<CM> cms) {
            return cms.stream().map(CMDTO::from).toList();
        }
    }
}
