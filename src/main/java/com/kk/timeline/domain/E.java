package com.kk.timeline.domain;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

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

    public E(String name) {
        this.name = name;
    }
}
