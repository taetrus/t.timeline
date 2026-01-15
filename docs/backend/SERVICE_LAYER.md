# Service Layer Design

## Core Service: TimelineService

File: `src/main/java/com/kk/timeline/service/TimelineService.java`

The service layer enforces timeline invariants and provides transactional boundaries for all CRUD operations. It depends on `EMRepository`, `SMRepository`, and `CMRepository`.

## Query Operations

- `getAllEMs`, `getEMById`, `getEMByName`
- `getSMsForEM`, `getSMById`, `getSMByName`
- `getCMsForSM`, `getCMById`, `getCMByName`
- `getActiveSMsAt`, `getActiveCMsAt`
- `getAllSMs`, `getAllCMs`
- Count helpers: `countEMs`, `countSMs`, `countCMs`

These methods are `@Transactional(readOnly = true)` and rely on repository time-range queries.

## Create Operations and Validation

### createEM

- Accepts `name` only or `name + bounds`.
- Validates `startTime < endTime` when both bounds are provided.

### createSM

- Verifies EM exists.
- Uses `SMRepository.findOverlappingSMs` to ensure no overlap with existing SMs.
- Calls `validateAndExpandEMBounds` to extend EM bounds if needed.
- Persists the SM after validation.

### createCM

- Verifies parent SM exists.
- Ensures CM starts at or after SM start time.
- Uses `CMRepository.findOverlappingCMs` to prevent overlap within the SM.
- Allows CM to extend beyond the SM end time (intentional).

## Update Operations

### updateEM

- Name-only update or name + bounds update.
- When bounds are updated, validates against existing SMs to ensure containment:
  - `em.startTime <= first SM startTime`
  - `em.endTime >= last SM endTime`

### updateSM

- Validates new time range does not overlap other SMs for the EM.
- Updates SM and recalculates EM time bounds via `recalculateEMBounds`.

### updateCM

- Validates CM start time is not before the parent SM start time.
- Ensures the new CM range does not overlap other CMs in the same SM.

## Delete Operations

### deleteEM

- Loads all SMs and their CMs, deletes CMs first, then SMs, then the EM.

### deleteSM

- Deletes all CMs for the SM, deletes the SM, then recalculates EM bounds.

### deleteCM

- Deletes the CM directly.

## Time-Bound Logic Summary

- EM bounds auto-expand on SM creation.
- EM bounds recalc after SM update or delete.
- SMs are non-overlapping per EM.
- CMs are non-overlapping per SM and can extend beyond SM end.
