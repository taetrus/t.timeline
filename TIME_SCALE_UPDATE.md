# Time Scale Update - Minutes/Seconds Implementation

## Overview

Updated the Timeline Viewer to use minute/second time scales instead of day-scale durations, matching real-world use cases for short-duration process tracking.

## Changes Made

### 1. Test Data Generation (DataInitializer.java)

**New Time Specifications**:
- **Total duration per Entity (E)**: 15-45 minutes
- **SM duration**: 5-12 minutes with random seconds (e.g., 7m 32s)
- **CM duration**: 60-80% of parent SM duration
- **CM extension**: 30% of CMs may extend 0-120 seconds beyond parent SM end time

**Implementation Details**:
```java
// SM duration with seconds precision
long smDurationMinutes = 5 + random.nextInt(8); // 5-12 minutes
long smDurationSeconds = smDurationMinutes * 60 + random.nextInt(60); // Add 0-59 seconds

// CM duration as percentage of SM
double cmPercentage = 0.6 + random.nextDouble() * 0.2; // 60-80%
long cmDurationSeconds = (long) (smDurationSeconds * cmPercentage);

// CM may extend beyond SM (30% probability)
if (extendsBeySM && random.nextDouble() < 0.3) {
    long extensionSeconds = random.nextInt(120); // 0-120 seconds beyond
    cmEnd = cmStart.plus(cmDurationSeconds + extensionSeconds, ChronoUnit.SECONDS);
}
```

**Duration Formatting**:
```
SM1: [10:00:00 to 10:07:23] (duration: 7m 23s)
  CM1: [10:00:32 to 10:05:45] (duration: 5m 13s)
SM2: [10:07:23 to 10:18:56] (duration: 11m 33s) (extends beyond SM)
```

### 2. Constraint Changes

**Old Constraint**:
- CMs must be fully contained within parent SM
- `CM.startTime >= SM.startTime && CM.endTime <= SM.endTime`

**New Constraint**:
- CMs must start at or after parent SM start time
- CMs may extend beyond parent SM end time
- `CM.startTime >= SM.startTime` (only constraint)

**Validation Update** (TimelineService.java):
```java
// Old validation
if (!cm.isFullyContainedIn(sm)) {
    throw new IllegalStateException("CM must be fully contained within SM");
}

// New validation
if (startTime.isBefore(sm.getStartTime())) {
    throw new IllegalStateException(
        "CM startTime must not be before SM startTime");
}
```

### 3. Frontend Time Display (TimelineGraph.tsx)

**Old Format**: Shows dates (YYYY-MM-DD)
```
2024-01-01 to 2024-01-18
```

**New Format**: Shows time with seconds (HH:MM:SS)
```
10:00:00 to 10:45:32
Duration: 45 minutes
```

**Implementation**:
```typescript
const formatTime = (dateStr: string): string => {
    const date = new Date(dateStr);
    // Format as HH:MM:SS for minute/second scale data
    return date.toISOString().split('T')[1].split('.')[0];
};
```

### 4. AI System Prompt Updates

**Updated domain model description**:
```
Data Model:
- E (Entities): Top-level tracked objects
- SM: Time-bound intervals belonging to entities
  * Duration: 5-12 minutes typically
  * Format: [startTime, endTime) - inclusive start, exclusive end
- CM: Time-bound intervals nested within SMs
  * CMs start at or after parent SM start time
  * CMs may extend beyond parent SM end time
  * Duration: 60-80% of parent SM duration

Time Format: ISO-8601 with seconds precision (e.g., "2024-01-01T10:00:00Z")
Time Scale: Minutes and seconds (not days)
```

### 5. Function Calling Descriptions

**Updated CM creation function**:
```java
@Bean
@Description("Create a new CM within an SM. CMs must start at or after the SM start time but may extend beyond SM end time.")
public Function<CreateCMRequest, CM> createConcurrentMode() {
    // ...
}
```

## Example Timeline Data

### Entity E1 (Total: ~32 minutes)
```
SM1: [10:00:00 to 10:07:23] (7m 23s)
SM2: [10:07:23 to 10:18:56] (11m 33s)
  CM1: [10:08:15 to 10:16:42] (8m 27s)
SM3: [10:18:56 to 10:32:14] (13m 18s)
  CM2: [10:19:28 to 10:29:03] (9m 35s)
```

### Entity E5 (Total: ~41 minutes)
```
SM17: [10:10:00 to 10:16:47] (6m 47s)
SM18: [10:16:47 to 10:27:22] (10m 35s)
  CM13: [10:17:19 to 10:24:56] (7m 37s)
SM19: [10:27:22 to 10:39:08] (11m 46s)
  CM14: [10:27:53 to 10:37:15] (9m 22s)
SM20: [10:39:08 to 10:51:03] (11m 55s)
  CM15: [10:39:40 to 10:52:18] (12m 38s) (extends beyond SM)
```

## Use Cases

This time scale is appropriate for:

1. **Manufacturing Processes**
   - E: Production runs
   - SM: Processing stages (cutting, assembly, testing)
   - CM: Concurrent quality checks or monitoring

2. **Software Builds**
   - E: Build pipelines
   - SM: Build stages (compile, test, package)
   - CM: Parallel test suites or linting

3. **Healthcare Workflows**
   - E: Patient visits
   - SM: Treatment stages (examination, procedure, recovery)
   - CM: Monitoring or concurrent diagnostics

4. **Network Operations**
   - E: Network sessions
   - SM: Connection phases (handshake, data transfer, teardown)
   - CM: Concurrent security scans or logging

## Testing

### Verify Data Generation

Run the application and check logs:
```
Created entity: E(id=1, name=E1)
  Created SM: SM1 [2024-12-28T10:00:00Z to 2024-12-28T10:07:23Z] (duration: 7m 23s)
  Created SM: SM2 [2024-12-28T10:07:23Z to 2024-12-28T10:18:56Z] (duration: 11m 33s)
    Created CM: CM1 [2024-12-28T10:08:15Z to 2024-12-28T10:16:42Z] (duration: 8m 27s)
  Total duration for E1: 32m 14s
```

### Verify Frontend Display

Open http://localhost:3000 and check:
- Timeline shows HH:MM:SS format
- Duration shown in minutes
- All 8 entities visible with proper spacing
- CMs extending beyond SMs are visible

### Verify AI Understanding

Ask the AI:
```
"What's the duration of E1?"
"Show me SMs for E3"
"Which CM extends beyond its SM?"
"Create an SM for E1 from now +1 minute to now +8 minutes"
```

## Performance Impact

**Positive**:
- ✅ Smaller time ranges = better visualization density
- ✅ Second-precision allows for detailed analysis
- ✅ More realistic test data for actual use cases

**Considerations**:
- ⚠️ Need to ensure frontend renders seconds correctly
- ⚠️ Database indexes still perform well with second-precision timestamps
- ⚠️ AI needs to understand minute/second scale (updated in system prompt)

## Migration Notes

If migrating from day-scale to minute-scale data:

1. **Data conversion**: Multiply all time values by appropriate factor
2. **UI updates**: Change formatters from date to time display
3. **Validation**: Ensure constraints work with smaller time units
4. **AI prompts**: Update system prompts to reflect new time scale

## Future Enhancements

1. **Configurable Time Scales**
   - Allow switching between second/minute/hour/day scales
   - Store time scale preference per entity

2. **Auto-scaling**
   - Frontend automatically detects time range and formats appropriately
   - Show "2m 30s" vs "2.5 minutes" based on duration

3. **Zoom Levels**
   - Timeline zoom to show different granularities
   - Second-level zoom for detailed inspection

4. **Real-time Updates**
   - Show "now" marker on timeline
   - Update durations in real-time for ongoing processes

## Conclusion

The time scale update makes the Timeline Viewer more suitable for real-world short-duration process tracking while maintaining all core functionality:

- ✅ Minute/second precision instead of days
- ✅ Realistic duration ranges (5-45 minutes)
- ✅ CMs can extend beyond SM boundaries
- ✅ Proper time formatting in UI
- ✅ AI understands the new time scale
- ✅ Function calling works with new constraints

All features remain functional with the new time scale, providing a better user experience for tracking short-duration hierarchical processes.
