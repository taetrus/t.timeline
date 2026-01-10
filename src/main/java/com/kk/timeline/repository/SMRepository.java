package com.kk.timeline.repository;

import com.kk.timeline.domain.SM;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

@Repository
public interface SMRepository extends JpaRepository<SM, Long> {
    @Query("SELECT s FROM SM s WHERE s.emId = :emId ORDER BY s.startTime")
    List<SM> findByEmIdOrderByStartTime(@Param("emId") Long emId);

    @Query("SELECT s FROM SM s WHERE s.emId = :emId AND s.startTime < :endTime AND s.endTime > :startTime")
    List<SM> findOverlappingSMs(@Param("emId") Long emId,
                                @Param("startTime") Instant startTime,
                                @Param("endTime") Instant endTime);

    @Query("SELECT s FROM SM s WHERE s.emId = :emId AND s.startTime <= :timestamp AND s.endTime > :timestamp")
    List<SM> findActiveSMsAt(@Param("emId") Long emId, @Param("timestamp") Instant timestamp);

    Optional<SM> findByName(String name);
}
