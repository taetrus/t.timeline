package com.kk.timeline.domain;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Entity
@Table(name = "concurrent_modes", indexes = {
    @Index(name = "idx_cm_sm_time", columnList = "sm_id,start_time,end_time")
})
@Data
@NoArgsConstructor
@AllArgsConstructor
public class CM {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "sm_id", nullable = false)
    private Long smId;

    @Column(name = "start_time", nullable = false)
    private Instant startTime;

    @Column(name = "end_time", nullable = false)
    private Instant endTime;

    @Column(nullable = false)
    private String name;

    @PrePersist
    @PreUpdate
    private void validate() {
        if (startTime == null || endTime == null) {
            throw new IllegalStateException("CM start and end times must not be null");
        }
        if (!startTime.isBefore(endTime)) {
            throw new IllegalStateException(
                String.format("CM startTime (%s) must be before endTime (%s)", startTime, endTime)
            );
        }
    }

    public CM(Long smId, Instant startTime, Instant endTime, String name) {
        this.smId = smId;
        this.startTime = startTime;
        this.endTime = endTime;
        this.name = name;
    }

    public boolean contains(Instant timestamp) {
        return !timestamp.isBefore(startTime) && timestamp.isBefore(endTime);
    }

    public boolean overlaps(Instant start, Instant end) {
        return startTime.isBefore(end) && endTime.isAfter(start);
    }

    public boolean isFullyContainedIn(SM sm) {
        return !startTime.isBefore(sm.getStartTime()) && !endTime.isAfter(sm.getEndTime());
    }
}
