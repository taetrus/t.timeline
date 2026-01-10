package com.kk.timeline.repository;

import com.kk.timeline.domain.CM;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

@Repository
public interface CMRepository extends JpaRepository<CM, Long> {
    @Query("SELECT c FROM CM c WHERE c.smId = :smId ORDER BY c.startTime")
    List<CM> findBySmIdOrderByStartTime(@Param("smId") Long smId);

    @Query("SELECT c FROM CM c WHERE c.smId = :smId AND c.startTime < :endTime AND c.endTime > :startTime")
    List<CM> findOverlappingCMs(@Param("smId") Long smId,
                                @Param("startTime") Instant startTime,
                                @Param("endTime") Instant endTime);

    @Query("SELECT c FROM CM c WHERE c.smId = :smId AND c.startTime <= :timestamp AND c.endTime > :timestamp")
    List<CM> findActiveCMsAt(@Param("smId") Long smId, @Param("timestamp") Instant timestamp);

    Optional<CM> findByName(String name);
}
