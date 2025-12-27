package com.kk.timeline.repository;

import com.kk.timeline.domain.S;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface SRepository extends JpaRepository<S, Long> {
    List<S> findBySmIdOrderByTimestamp(Long smId);
}
