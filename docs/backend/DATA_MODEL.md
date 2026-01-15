# Data Model Design

## Overview

The backend models a hierarchical timeline:

- **EM (Entity)**: top-level tracked object.
- **SM (State Machine)**: time interval within an EM.
- **CM (Concurrent Mode)**: nested interval within a state machine.
- **S (Sensor)**: time-stamped sensor readings tied to a state machine.

All timestamps use `java.time.Instant` and are treated as UTC.

```plantuml
@startuml
class EM {
  id: Long
  name: String
  startTime: Instant
  endTime: Instant
}

class SM {
  id: Long
  emId: Long
  name: String
  startTime: Instant
  endTime: Instant
}

class CM {
  id: Long
  smId: Long
  name: String
  startTime: Instant
  endTime: Instant
}

EM "1" --> "0..*" SM : emId
SM "1" --> "0..*" CM : smId
@enduml
```

## Entity: EM

File: `src/main/java/com/kk/timeline/domain/EM.java`

Fields:
- `id` (Long, PK, auto-generated)
- `name` (String, unique, non-null)
- `startTime` (Instant, nullable)
- `endTime` (Instant, nullable)

Design notes:
- `startTime` and `endTime` are optional. They can be derived from the earliest and latest SMs.
- The service layer expands or recalculates bounds when SMs are created, updated, or deleted.

## State Machine: SM

File: `src/main/java/com/kk/timeline/domain/SM.java`

Fields:
- `id` (Long, PK)
- `emId` (Long, FK by convention)
- `startTime` (Instant, non-null)
- `endTime` (Instant, non-null)
- `name` (String, non-null)

Constraints and validation:
- `@PrePersist` and `@PreUpdate` enforce `startTime < endTime`.
- Service layer prevents overlap within the same EM.

Indexes:
- `idx_sm_em_time` on `(em_id, start_time, end_time)` for overlap and range queries.

Time semantics:
- The system treats intervals as `[startTime, endTime)`.

## Concurrent Mode: CM

File: `src/main/java/com/kk/timeline/domain/CM.java`

Fields:
- `id` (Long, PK)
- `smId` (Long, FK by convention)
- `startTime` (Instant, non-null)
- `endTime` (Instant, non-null)
- `name` (String, non-null)

Constraints and validation:
- `@PrePersist` and `@PreUpdate` enforce `startTime < endTime`.
- Service layer enforces `startTime >= parent SM startTime`.
- CMs may extend beyond SM end time (intentional design).
- Overlap is prevented within a single SM.

Indexes:
- `idx_cm_sm_time` on `(sm_id, start_time, end_time)`.

## Sensor: S

File: `src/main/java/com/kk/timeline/domain/S.java`

Fields:
- `id` (Long, PK)
- `smId` (Long, FK by convention)
- `timestamp` (Instant, non-null)
- `r`, `p`, `w`, `pa`, `peakCapacity` (Double, non-null)
- `type` (Enum: OPERATIONAL, DIAGNOSTIC, CALIBRATION)

Indexes:
- `idx_s_sm_timestamp` on `(sm_id, timestamp)`.
- `idx_s_timestamp` on `(timestamp)`.

## Relationship Modeling

The entities store FK values as scalar IDs rather than JPA `@ManyToOne`/`@OneToMany`. This keeps the domain model simple and avoids implicit cascades. Relationship traversal is done explicitly via repository queries.

## Timezone and Serialization

- Application runs in UTC (`TimelineApplication` and `JacksonConfig`).
- API responses serialize `Instant` as ISO-8601 UTC strings.
- AI tool responses use `AIResponseDTO` to ensure UTC formatting.
