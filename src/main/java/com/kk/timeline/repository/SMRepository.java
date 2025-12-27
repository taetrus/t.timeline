package com.kk.timeline.repository;

import com.kk.timeline.domain.SM;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.List;

@Repository
public interface SMRepository extends JpaRepository<SM, Long> {
    @Query("SELECT s FROM SM s WHERE s.eId = :eId ORDER BY s.startTime")
    List<SM> findByEIdOrderByStartTime(@Param("eId") Long eId);

    @Query("SELECT s FROM SM s WHERE s.eId = :eId AND s.startTime < :endTime AND s.endTime > :startTime")
    List<SM> findOverlappingSMs(@Param("eId") Long eId,
                                @Param("startTime") Instant startTime,
                                @Param("endTime") Instant endTime);

    @Query("SELECT s FROM SM s WHERE s.eId = :eId AND s.startTime <= :timestamp AND s.endTime > :timestamp")
    List<SM> findActiveSMsAt(@Param("eId") Long eId, @Param("timestamp") Instant timestamp);
}
