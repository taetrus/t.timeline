package com.kk.timeline.domain;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Entity
@Table(name = "entities")
@Data
@NoArgsConstructor
@AllArgsConstructor
public class E {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true)
    private String name;

    @Column
    private Instant startTime;

    @Column
    private Instant endTime;

    public E(String name) {
        this.name = name;
    }

    public E(String name, Instant startTime, Instant endTime) {
        this.name = name;
        this.startTime = startTime;
        this.endTime = endTime;
    }
}
