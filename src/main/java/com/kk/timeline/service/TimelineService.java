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

    @Transactional
    public E createEntity(String name, Instant startTime, Instant endTime) {
        if (startTime != null && endTime != null && startTime.isAfter(endTime)) {
            throw new IllegalArgumentException("Entity startTime must be before endTime");
        }
        return eRepository.save(new E(name, startTime, endTime));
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
        E entity = eRepository.findById(eId)
            .orElseThrow(() -> new IllegalArgumentException("Entity not found: " + eId));

        // Validate no overlapping SMs
        List<SM> overlapping = smRepository.findOverlappingSMs(eId, startTime, endTime);
        if (!overlapping.isEmpty()) {
            throw new IllegalStateException(
                String.format("State machine overlaps with existing SM(s): %s", overlapping)
            );
        }

        // Validate and auto-expand E's time bounds
        validateAndExpandEntityBounds(entity, startTime, endTime);

        SM sm = new SM(eId, startTime, endTime, name);
        return smRepository.save(sm);
    }

    /**
     * Validates SM times against E bounds and auto-expands E bounds if needed.
     * E.startTime must be <= first SM startTime
     * E.endTime must be >= last SM endTime
     */
    private void validateAndExpandEntityBounds(E entity, Instant smStartTime, Instant smEndTime) {
        boolean updated = false;

        // If E has no startTime or SM starts before E, expand E's startTime
        if (entity.getStartTime() == null || smStartTime.isBefore(entity.getStartTime())) {
            entity.setStartTime(smStartTime);
            updated = true;
        }

        // If E has no endTime or SM ends after E, expand E's endTime
        if (entity.getEndTime() == null || smEndTime.isAfter(entity.getEndTime())) {
            entity.setEndTime(smEndTime);
            updated = true;
        }

        if (updated) {
            eRepository.save(entity);
        }
    }

    /**
     * Recalculates E's time bounds based on its SMs.
     * Called after SM deletion or update.
     */
    private void recalculateEntityBounds(Long eId) {
        E entity = eRepository.findById(eId)
            .orElseThrow(() -> new IllegalArgumentException("Entity not found: " + eId));

        List<SM> sms = smRepository.findByEIdOrderByStartTime(eId);

        if (sms.isEmpty()) {
            // No SMs, clear the time bounds
            entity.setStartTime(null);
            entity.setEndTime(null);
        } else {
            // Find min start and max end from SMs
            Instant minStart = sms.stream()
                .map(SM::getStartTime)
                .min(Instant::compareTo)
                .orElse(null);
            Instant maxEnd = sms.stream()
                .map(SM::getEndTime)
                .max(Instant::compareTo)
                .orElse(null);

            entity.setStartTime(minStart);
            entity.setEndTime(maxEnd);
        }

        eRepository.save(entity);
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

    // ============ Update Operations ============

    @Transactional
    public E updateEntity(Long id, String name) {
        E entity = eRepository.findById(id)
            .orElseThrow(() -> new IllegalArgumentException("Entity not found: " + id));
        if (name != null) {
            entity.setName(name);
        }
        return eRepository.save(entity);
    }

    @Transactional
    public E updateEntity(Long id, String name, Instant startTime, Instant endTime) {
        E entity = eRepository.findById(id)
            .orElseThrow(() -> new IllegalArgumentException("Entity not found: " + id));

        Instant newStartTime = startTime != null ? startTime : entity.getStartTime();
        Instant newEndTime = endTime != null ? endTime : entity.getEndTime();

        // Validate start < end if both are set
        if (newStartTime != null && newEndTime != null && newStartTime.isAfter(newEndTime)) {
            throw new IllegalArgumentException("Entity startTime must be before endTime");
        }

        // Validate against existing SMs
        List<SM> sms = smRepository.findByEIdOrderByStartTime(id);
        if (!sms.isEmpty()) {
            Instant firstSmStart = sms.stream()
                .map(SM::getStartTime)
                .min(Instant::compareTo)
                .orElse(null);
            Instant lastSmEnd = sms.stream()
                .map(SM::getEndTime)
                .max(Instant::compareTo)
                .orElse(null);

            if (newStartTime != null && firstSmStart != null && newStartTime.isAfter(firstSmStart)) {
                throw new IllegalStateException(
                    String.format("Entity startTime (%s) must be <= first SM startTime (%s)",
                        newStartTime, firstSmStart)
                );
            }
            if (newEndTime != null && lastSmEnd != null && newEndTime.isBefore(lastSmEnd)) {
                throw new IllegalStateException(
                    String.format("Entity endTime (%s) must be >= last SM endTime (%s)",
                        newEndTime, lastSmEnd)
                );
            }
        }

        if (name != null) entity.setName(name);
        if (startTime != null) entity.setStartTime(startTime);
        if (endTime != null) entity.setEndTime(endTime);

        return eRepository.save(entity);
    }

    @Transactional
    public SM updateStateMachine(Long id, String name, Instant startTime, Instant endTime) {
        SM sm = smRepository.findById(id)
            .orElseThrow(() -> new IllegalArgumentException("State machine not found: " + id));

        Instant newStartTime = startTime != null ? startTime : sm.getStartTime();
        Instant newEndTime = endTime != null ? endTime : sm.getEndTime();

        // Check for overlaps with other SMs (excluding this one)
        List<SM> overlapping = smRepository.findOverlappingSMs(sm.getEId(), newStartTime, newEndTime);
        overlapping.removeIf(s -> s.getId().equals(id));
        if (!overlapping.isEmpty()) {
            throw new IllegalStateException(
                String.format("Updated time range overlaps with existing SM(s): %s", overlapping)
            );
        }

        if (name != null) sm.setName(name);
        if (startTime != null) sm.setStartTime(startTime);
        if (endTime != null) sm.setEndTime(endTime);
        SM savedSm = smRepository.save(sm);

        // Recalculate E's time bounds after SM update
        recalculateEntityBounds(sm.getEId());

        return savedSm;
    }

    @Transactional
    public CM updateConcurrentMode(Long id, String name, Instant startTime, Instant endTime) {
        CM cm = cmRepository.findById(id)
            .orElseThrow(() -> new IllegalArgumentException("Concurrent mode not found: " + id));

        SM parentSm = smRepository.findById(cm.getSmId())
            .orElseThrow(() -> new IllegalArgumentException("Parent SM not found: " + cm.getSmId()));

        Instant newStartTime = startTime != null ? startTime : cm.getStartTime();
        Instant newEndTime = endTime != null ? endTime : cm.getEndTime();

        // Validate start time
        if (newStartTime.isBefore(parentSm.getStartTime())) {
            throw new IllegalStateException(
                String.format("CM startTime (%s) must not be before SM startTime (%s)",
                    newStartTime, parentSm.getStartTime())
            );
        }

        // Check for overlaps with other CMs (excluding this one)
        List<CM> overlapping = cmRepository.findOverlappingCMs(cm.getSmId(), newStartTime, newEndTime);
        overlapping.removeIf(c -> c.getId().equals(id));
        if (!overlapping.isEmpty()) {
            throw new IllegalStateException(
                String.format("Updated time range overlaps with existing CM(s): %s", overlapping)
            );
        }

        if (name != null) cm.setName(name);
        if (startTime != null) cm.setStartTime(startTime);
        if (endTime != null) cm.setEndTime(endTime);
        return cmRepository.save(cm);
    }

    // ============ Delete Operations ============

    @Transactional
    public void deleteEntity(Long id) {
        E entity = eRepository.findById(id)
            .orElseThrow(() -> new IllegalArgumentException("Entity not found: " + id));
        // Delete all SMs and their CMs first
        List<SM> sms = smRepository.findByEIdOrderByStartTime(id);
        for (SM sm : sms) {
            List<CM> cms = cmRepository.findBySmIdOrderByStartTime(sm.getId());
            cmRepository.deleteAll(cms);
        }
        smRepository.deleteAll(sms);
        eRepository.delete(entity);
    }

    @Transactional
    public void deleteStateMachine(Long id) {
        SM sm = smRepository.findById(id)
            .orElseThrow(() -> new IllegalArgumentException("State machine not found: " + id));
        Long eId = sm.getEId();

        // Delete all CMs first
        List<CM> cms = cmRepository.findBySmIdOrderByStartTime(id);
        cmRepository.deleteAll(cms);
        smRepository.delete(sm);

        // Recalculate E's time bounds after SM deletion
        recalculateEntityBounds(eId);
    }

    @Transactional
    public void deleteConcurrentMode(Long id) {
        CM cm = cmRepository.findById(id)
            .orElseThrow(() -> new IllegalArgumentException("Concurrent mode not found: " + id));
        cmRepository.delete(cm);
    }

    // ============ Additional Query Operations ============

    @Transactional(readOnly = true)
    public List<SM> getAllStateMachines() {
        return smRepository.findAll();
    }

    @Transactional(readOnly = true)
    public List<CM> getAllConcurrentModes() {
        return cmRepository.findAll();
    }

    @Transactional(readOnly = true)
    public long countEntities() {
        return eRepository.count();
    }

    @Transactional(readOnly = true)
    public long countStateMachines() {
        return smRepository.count();
    }

    @Transactional(readOnly = true)
    public long countConcurrentModes() {
        return cmRepository.count();
    }
}
