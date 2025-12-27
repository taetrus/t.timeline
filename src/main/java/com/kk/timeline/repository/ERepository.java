package com.kk.timeline.repository;

import com.kk.timeline.domain.E;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface ERepository extends JpaRepository<E, Long> {
    Optional<E> findByName(String name);
}
