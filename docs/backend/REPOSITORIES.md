# Repository Design

Repositories are thin JPA interfaces with focused JPQL queries to support time-based validation and lookup.

## ERepository

File: `src/main/java/com/kk/timeline/repository/ERepository.java`

- `findByName(String name)` for lookup used by AI tools and validation.

## SMRepository

File: `src/main/java/com/kk/timeline/repository/SMRepository.java`

Queries:
- `findByEIdOrderByStartTime` for ordered SM retrieval per entity.
- `findOverlappingSMs` for overlap detection: `startTime < endTime` AND `endTime > startTime`.
- `findActiveSMsAt` for active-at-time queries.

## CMRepository

File: `src/main/java/com/kk/timeline/repository/CMRepository.java`

Queries:
- `findBySmIdOrderByStartTime` for ordered CM retrieval per state machine.
- `findOverlappingCMs` for overlap detection within a state machine.
- `findActiveCMsAt` for active-at-time queries.

## SRepository

File: `src/main/java/com/kk/timeline/repository/SRepository.java`

- `findBySmIdOrderByTimestamp` for ordered sensor samples.

## Query Semantics

The overlap queries use the standard interval intersection rule:

- Overlap exists when `startA < endB` AND `endA > startB`.

The active-at-time queries follow `[startTime, endTime)` semantics with:

- `startTime <= timestamp < endTime`.
