package com.kk.timeline.repository;

import com.kk.timeline.domain.EM;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface EMRepository extends JpaRepository<EM, Long> {
    Optional<EM> findByName(String name);
}
