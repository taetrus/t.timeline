package com.kk.timeline.domain;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Entity
@Table(name = "sms", indexes = {
    @Index(name = "idx_sm_em_time", columnList = "em_id,start_time,end_time")
})
@Data
@NoArgsConstructor
@AllArgsConstructor
public class SM {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "em_id", nullable = false)
    private Long emId;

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
            throw new IllegalStateException("SM start and end times must not be null");
        }
        if (!startTime.isBefore(endTime)) {
            throw new IllegalStateException(
                String.format("SM startTime (%s) must be before endTime (%s)", startTime, endTime)
            );
        }
    }

    public SM(Long emId, Instant startTime, Instant endTime, String name) {
        this.emId = emId;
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
}
