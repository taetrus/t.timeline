package com.kk.timeline.domain;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Entity
@Table(name = "sensors", indexes = {
    @Index(name = "idx_s_sm_timestamp", columnList = "sm_id,timestamp"),
    @Index(name = "idx_s_timestamp", columnList = "timestamp")
})
@Data
@NoArgsConstructor
@AllArgsConstructor
public class S {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "sm_id", nullable = false)
    private Long smId;

    @Column(nullable = false)
    private Instant timestamp;

    @Column(nullable = false)
    private Double r;

    @Column(nullable = false)
    private Double p;

    @Column(nullable = false)
    private Double w;

    @Column(nullable = false)
    private Double pa;

    @Column(name = "peak_capacity", nullable = false)
    private Double peakCapacity;

    @Column(nullable = false)
    @Enumerated(EnumType.STRING)
    private SensorType type;

    public S(Long smId, Instant timestamp, Double r, Double p, Double w, Double pa,
             Double peakCapacity, SensorType type) {
        this.smId = smId;
        this.timestamp = timestamp;
        this.r = r;
        this.p = p;
        this.w = w;
        this.pa = pa;
        this.peakCapacity = peakCapacity;
        this.type = type;
    }

    public enum SensorType {
        OPERATIONAL,
        DIAGNOSTIC,
        CALIBRATION
    }
}
