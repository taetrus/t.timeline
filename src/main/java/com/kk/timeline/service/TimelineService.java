package com.kk.timeline.service;

import com.kk.timeline.domain.CM;
import com.kk.timeline.domain.E;
import com.kk.timeline.domain.SM;
import com.kk.timeline.repository.CMRepository;
import com.kk.timeline.repository.ERepository;
import com.kk.timeline.repository.SMRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

@Service
@RequiredArgsConstructor
public class TimelineService {

    private final ERepository eRepository;
    private final SMRepository smRepository;
    private final CMRepository cmRepository;

    @Transactional(readOnly = true)
    public List<E> getAllEntities() {
        return eRepository.findAll();
    }

    @Transactional(readOnly = true)
    public Optional<E> getEntityById(Long id) {
        return eRepository.findById(id);
    }

    @Transactional(readOnly = true)
    public Optional<E> getEntityByName(String name) {
        return eRepository.findByName(name);
    }

    @Transactional
    public E createEntity(String name) {
        return eRepository.save(new E(name));
    }

    @Transactional(readOnly = true)
    public List<SM> getStateMachinesForEntity(Long eId) {
        return smRepository.findByEIdOrderByStartTime(eId);
    }

    @Transactional(readOnly = true)
    public Optional<SM> getStateMachineById(Long id) {
        return smRepository.findById(id);
    }

    @Transactional
    public SM createStateMachine(Long eId, String name, Instant startTime, Instant endTime) {
        // Validate no overlapping SMs
        List<SM> overlapping = smRepository.findOverlappingSMs(eId, startTime, endTime);
        if (!overlapping.isEmpty()) {
            throw new IllegalStateException(
                String.format("State machine overlaps with existing SM(s): %s", overlapping)
            );
        }

        SM sm = new SM(eId, startTime, endTime, name);
        return smRepository.save(sm);
    }

    @Transactional(readOnly = true)
    public List<CM> getConcurrentModesForStateMachine(Long smId) {
        return cmRepository.findBySmIdOrderByStartTime(smId);
    }

    @Transactional(readOnly = true)
    public Optional<CM> getConcurrentModeById(Long id) {
        return cmRepository.findById(id);
    }

    @Transactional
    public CM createConcurrentMode(Long smId, String name, Instant startTime, Instant endTime) {
        // Get the parent SM
        SM sm = smRepository.findById(smId)
            .orElseThrow(() -> new IllegalArgumentException("SM not found: " + smId));

        // Note: CMs can extend beyond SM boundaries (may terminate after SM terminates)
        // Only validate that CM starts within or after SM start
        CM cm = new CM(smId, startTime, endTime, name);
        if (startTime.isBefore(sm.getStartTime())) {
            throw new IllegalStateException(
                String.format("CM startTime (%s) must not be before SM startTime (%s)",
                    startTime, sm.getStartTime())
            );
        }

        // Validate no overlapping CMs
        List<CM> overlapping = cmRepository.findOverlappingCMs(smId, startTime, endTime);
        if (!overlapping.isEmpty()) {
            throw new IllegalStateException(
                String.format("Concurrent mode overlaps with existing CM(s): %s", overlapping)
            );
        }

        return cmRepository.save(cm);
    }

    @Transactional(readOnly = true)
    public List<SM> getActiveStateMachinesAt(Long eId, Instant timestamp) {
        return smRepository.findActiveSMsAt(eId, timestamp);
    }

    @Transactional(readOnly = true)
    public List<CM> getActiveConcurrentModesAt(Long smId, Instant timestamp) {
        return cmRepository.findActiveCMsAt(smId, timestamp);
    }
}
