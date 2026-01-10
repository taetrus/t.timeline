package com.kk.timeline.service;

import com.kk.timeline.domain.CM;
import com.kk.timeline.domain.EM;
import com.kk.timeline.domain.SM;
import com.kk.timeline.repository.CMRepository;
import com.kk.timeline.repository.EMRepository;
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

    private final EMRepository emRepository;
    private final SMRepository smRepository;
    private final CMRepository cmRepository;

    // ============ EM Query Operations ============

    @Transactional(readOnly = true)
    public List<EM> getAllEMs() {
        return emRepository.findAll();
    }

    @Transactional(readOnly = true)
    public Optional<EM> getEMById(Long id) {
        return emRepository.findById(id);
    }

    @Transactional(readOnly = true)
    public Optional<EM> getEMByName(String name) {
        return emRepository.findByName(name);
    }

    // ============ SM Query Operations ============

    @Transactional(readOnly = true)
    public List<SM> getSMsForEM(Long emId) {
        return smRepository.findByEmIdOrderByStartTime(emId);
    }

    @Transactional(readOnly = true)
    public Optional<SM> getSMById(Long id) {
        return smRepository.findById(id);
    }

    @Transactional(readOnly = true)
    public Optional<SM> getSMByName(String name) {
        return smRepository.findByName(name);
    }

    @Transactional(readOnly = true)
    public List<SM> getAllSMs() {
        return smRepository.findAll();
    }

    @Transactional(readOnly = true)
    public List<SM> getActiveSMsAt(Long emId, Instant timestamp) {
        return smRepository.findActiveSMsAt(emId, timestamp);
    }

    // ============ CM Query Operations ============

    @Transactional(readOnly = true)
    public List<CM> getCMsForSM(Long smId) {
        return cmRepository.findBySmIdOrderByStartTime(smId);
    }

    @Transactional(readOnly = true)
    public Optional<CM> getCMById(Long id) {
        return cmRepository.findById(id);
    }

    @Transactional(readOnly = true)
    public Optional<CM> getCMByName(String name) {
        return cmRepository.findByName(name);
    }

    @Transactional(readOnly = true)
    public List<CM> getAllCMs() {
        return cmRepository.findAll();
    }

    @Transactional(readOnly = true)
    public List<CM> getActiveCMsAt(Long smId, Instant timestamp) {
        return cmRepository.findActiveCMsAt(smId, timestamp);
    }

    // ============ EM Create Operations ============

    @Transactional
    public EM createEM(String name) {
        return emRepository.save(new EM(name));
    }

    @Transactional
    public EM createEM(String name, Instant startTime, Instant endTime) {
        if (startTime != null && endTime != null && startTime.isAfter(endTime)) {
            throw new IllegalArgumentException("EM startTime must be before endTime");
        }
        return emRepository.save(new EM(name, startTime, endTime));
    }

    // ============ SM Create Operations ============

    @Transactional
    public SM createSM(Long emId, String name, Instant startTime, Instant endTime) {
        EM em = emRepository.findById(emId)
            .orElseThrow(() -> new IllegalArgumentException("EM not found: " + emId));

        // Validate no overlapping SMs
        List<SM> overlapping = smRepository.findOverlappingSMs(emId, startTime, endTime);
        if (!overlapping.isEmpty()) {
            throw new IllegalStateException(
                String.format("SM overlaps with existing SM(s): %s", overlapping)
            );
        }

        // Validate and auto-expand EM's time bounds
        validateAndExpandEMBounds(em, startTime, endTime);

        SM sm = new SM(emId, startTime, endTime, name);
        return smRepository.save(sm);
    }

    /**
     * Validates SM times against EM bounds and auto-expands EM bounds if needed.
     * EM.startTime must be <= first SM startTime
     * EM.endTime must be >= last SM endTime
     */
    private void validateAndExpandEMBounds(EM em, Instant smStartTime, Instant smEndTime) {
        boolean updated = false;

        // If EM has no startTime or SM starts before EM, expand EM's startTime
        if (em.getStartTime() == null || smStartTime.isBefore(em.getStartTime())) {
            em.setStartTime(smStartTime);
            updated = true;
        }

        // If EM has no endTime or SM ends after EM, expand EM's endTime
        if (em.getEndTime() == null || smEndTime.isAfter(em.getEndTime())) {
            em.setEndTime(smEndTime);
            updated = true;
        }

        if (updated) {
            emRepository.save(em);
        }
    }

    /**
     * Recalculates EM's time bounds based on its SMs.
     * Called after SM deletion or update.
     */
    private void recalculateEMBounds(Long emId) {
        EM em = emRepository.findById(emId)
            .orElseThrow(() -> new IllegalArgumentException("EM not found: " + emId));

        List<SM> sms = smRepository.findByEmIdOrderByStartTime(emId);

        if (sms.isEmpty()) {
            // No SMs, clear the time bounds
            em.setStartTime(null);
            em.setEndTime(null);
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

            em.setStartTime(minStart);
            em.setEndTime(maxEnd);
        }

        emRepository.save(em);
    }

    // ============ CM Create Operations ============

    @Transactional
    public CM createCM(Long smId, String name, Instant startTime, Instant endTime) {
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
                String.format("CM overlaps with existing CM(s): %s", overlapping)
            );
        }

        return cmRepository.save(cm);
    }

    // ============ EM Update Operations ============

    @Transactional
    public EM updateEM(Long id, String name) {
        EM em = emRepository.findById(id)
            .orElseThrow(() -> new IllegalArgumentException("EM not found: " + id));
        if (name != null) {
            em.setName(name);
        }
        return emRepository.save(em);
    }

    @Transactional
    public EM updateEM(Long id, String name, Instant startTime, Instant endTime) {
        EM em = emRepository.findById(id)
            .orElseThrow(() -> new IllegalArgumentException("EM not found: " + id));

        Instant newStartTime = startTime != null ? startTime : em.getStartTime();
        Instant newEndTime = endTime != null ? endTime : em.getEndTime();

        // Validate start < end if both are set
        if (newStartTime != null && newEndTime != null && newStartTime.isAfter(newEndTime)) {
            throw new IllegalArgumentException("EM startTime must be before endTime");
        }

        // Validate against existing SMs
        List<SM> sms = smRepository.findByEmIdOrderByStartTime(id);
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
                    String.format("EM startTime (%s) must be <= first SM startTime (%s)",
                        newStartTime, firstSmStart)
                );
            }
            if (newEndTime != null && lastSmEnd != null && newEndTime.isBefore(lastSmEnd)) {
                throw new IllegalStateException(
                    String.format("EM endTime (%s) must be >= last SM endTime (%s)",
                        newEndTime, lastSmEnd)
                );
            }
        }

        if (name != null) em.setName(name);
        if (startTime != null) em.setStartTime(startTime);
        if (endTime != null) em.setEndTime(endTime);

        return emRepository.save(em);
    }

    // ============ SM Update Operations ============

    @Transactional
    public SM updateSM(Long id, String name, Instant startTime, Instant endTime) {
        SM sm = smRepository.findById(id)
            .orElseThrow(() -> new IllegalArgumentException("SM not found: " + id));

        Instant newStartTime = startTime != null ? startTime : sm.getStartTime();
        Instant newEndTime = endTime != null ? endTime : sm.getEndTime();

        // Check for overlaps with other SMs (excluding this one)
        List<SM> overlapping = smRepository.findOverlappingSMs(sm.getEmId(), newStartTime, newEndTime);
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

        // Recalculate EM's time bounds after SM update
        recalculateEMBounds(sm.getEmId());

        return savedSm;
    }

    // ============ CM Update Operations ============

    @Transactional
    public CM updateCM(Long id, String name, Instant startTime, Instant endTime) {
        CM cm = cmRepository.findById(id)
            .orElseThrow(() -> new IllegalArgumentException("CM not found: " + id));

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
    public void deleteEM(Long id) {
        EM em = emRepository.findById(id)
            .orElseThrow(() -> new IllegalArgumentException("EM not found: " + id));
        // Delete all SMs and their CMs first
        List<SM> sms = smRepository.findByEmIdOrderByStartTime(id);
        for (SM sm : sms) {
            List<CM> cms = cmRepository.findBySmIdOrderByStartTime(sm.getId());
            cmRepository.deleteAll(cms);
        }
        smRepository.deleteAll(sms);
        emRepository.delete(em);
    }

    @Transactional
    public void deleteSM(Long id) {
        SM sm = smRepository.findById(id)
            .orElseThrow(() -> new IllegalArgumentException("SM not found: " + id));
        Long emId = sm.getEmId();

        // Delete all CMs first
        List<CM> cms = cmRepository.findBySmIdOrderByStartTime(id);
        cmRepository.deleteAll(cms);
        smRepository.delete(sm);

        // Recalculate EM's time bounds after SM deletion
        recalculateEMBounds(emId);
    }

    @Transactional
    public void deleteCM(Long id) {
        CM cm = cmRepository.findById(id)
            .orElseThrow(() -> new IllegalArgumentException("CM not found: " + id));
        cmRepository.delete(cm);
    }

    // ============ Count Operations ============

    @Transactional(readOnly = true)
    public long countEMs() {
        return emRepository.count();
    }

    @Transactional(readOnly = true)
    public long countSMs() {
        return smRepository.count();
    }

    @Transactional(readOnly = true)
    public long countCMs() {
        return cmRepository.count();
    }
}
