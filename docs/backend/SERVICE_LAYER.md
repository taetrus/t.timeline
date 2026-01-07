# Service Layer Design

## Core Service: TimelineService

File: `src/main/java/com/kk/timeline/service/TimelineService.java`

The service layer enforces timeline invariants and provides transactional boundaries for all CRUD operations. It depends on `ERepository`, `SMRepository`, and `CMRepository`.

## Query Operations

- `getAllEntities`, `getEntityById`, `getEntityByName`.
- `getStateMachinesForEntity`, `getStateMachineById`.
- `getConcurrentModesForStateMachine`, `getConcurrentModeById`.
- `getActiveStateMachinesAt`, `getActiveConcurrentModesAt`.
- `getAllStateMachines`, `getAllConcurrentModes`.
- Count helpers: `countEntities`, `countStateMachines`, `countConcurrentModes`.

These methods are `@Transactional(readOnly = true)` and rely on repository time-range queries.

## Create Operations and Validation

### createEntity

- Accepts `name` only or `name + bounds`.
- Validates `startTime < endTime` when both bounds are provided.

### createStateMachine

- Verifies entity exists.
- Uses `SMRepository.findOverlappingSMs` to ensure no overlap with existing SMs.
- Calls `validateAndExpandEntityBounds` to extend entity bounds if needed.
- Persists the SM after validation.

### createConcurrentMode

- Verifies parent SM exists.
- Ensures CM starts at or after SM start time.
- Uses `CMRepository.findOverlappingCMs` to prevent overlap within the SM.
- Allows CM to extend beyond the SM end time (intentional).

## Update Operations

### updateEntity

- Name-only update or name + bounds update.
- When bounds are updated, validates against existing SMs to ensure containment:
  - `entity.startTime <= first SM startTime`
  - `entity.endTime >= last SM endTime`

### updateStateMachine

- Validates new time range does not overlap other SMs for the entity.
- Updates SM and recalculates the entity time bounds via `recalculateEntityBounds`.

### updateConcurrentMode

- Validates CM start time is not before the parent SM start time.
- Ensures the new CM range does not overlap other CMs in the same SM.

## Delete Operations

### deleteEntity

- Loads all SMs and their CMs, deletes CMs first, then SMs, then the entity.

### deleteStateMachine

- Deletes all CMs for the SM, deletes the SM, then recalculates entity bounds.

### deleteConcurrentMode

- Deletes the CM directly.

## Time-Bound Logic Summary

- Entity bounds auto-expand on SM creation.
- Entity bounds recalc after SM update or delete.
- SMs are non-overlapping per entity.
- CMs are non-overlapping per SM and can extend beyond SM end.
