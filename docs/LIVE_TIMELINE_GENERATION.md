# Live Timeline Generation

This document provides comprehensive documentation for the real-time timeline generation system in the Timeline Viewer application. The system generates hierarchical time-bound intervals (EM/SM/CM) dynamically with configurable speed multiplier for compressed-time simulation.

## Table of Contents

1. [Architecture Overview](#architecture-overview)
2. [Core Components](#core-components)
3. [Generation Flow](#generation-flow)
4. [SSE Real-Time Streaming](#sse-real-time-streaming)
5. [Frontend Event Handling](#frontend-event-handling)
6. [Configuration & Constants](#configuration--constants)
7. [PlantUML Diagrams](#plantuml-diagrams)
8. [API Reference](#api-reference)

---

## Architecture Overview

The live timeline generation system uses a **concurrent, event-driven model** that generates EM/SM/CM entities dynamically and broadcasts changes to connected clients via Server-Sent Events (SSE).

### High-Level Architecture

```
┌─────────────────────────────────────────────────────────────────────────────┐
│                              BACKEND (Spring Boot)                          │
│  ┌─────────────────────┐    ┌──────────────────────┐    ┌────────────────┐ │
│  │ LiveTimelineController│──►│ LiveTimelineGenerator │──►│ TimelineService│ │
│  │    (REST API)        │    │  (Concurrent Engine) │    │ (Business Logic)│ │
│  └─────────────────────┘    └──────────────────────┘    └────────────────┘ │
│            │                          │                         │          │
│            │                          ▼                         ▼          │
│            │                  ┌──────────────┐          ┌──────────────┐   │
│            │                  │ SSE Emitters │          │  Repository  │   │
│            │                  │   (Clients)  │          │    Layer     │   │
│            │                  └──────────────┘          └──────────────┘   │
└────────────│───────────────────────────│────────────────────────│──────────┘
             │                           │                        │
             │ GET /api/timeline/live/*  │ SSE Events             │ H2 DB
             ▼                           ▼                        ▼
┌─────────────────────────────────────────────────────────────────────────────┐
│                            FRONTEND (React)                                 │
│  ┌─────────────────┐    ┌──────────────┐    ┌───────────────────┐          │
│  │LiveControlPanel │    │  useLiveFeed │    │ConfigurableTimeline│          │
│  │  (Controls)     │    │  (SSE Hook)  │    │  (Visualization)  │          │
│  └─────────────────┘    └──────────────┘    └───────────────────┘          │
└─────────────────────────────────────────────────────────────────────────────┘
```

---

## Core Components

### 1. LiveTimelineGenerator (`live/LiveTimelineGenerator.java`)

The heart of the live generation system. Manages concurrent generation contexts and broadcasts events.

**Key Responsibilities:**
- Manages multiple active EM generation contexts concurrently
- Schedules SM/CM creation and completion events
- Broadcasts state changes via SSE to all subscribers
- Handles speed multiplier for time compression

**Thread Model:**
- Uses `ScheduledExecutorService` with 10-thread pool
- Each EM runs independently with its own `GenerationContext`
- Non-blocking event scheduling

### 2. GenerationContext

Tracks the state of an active EM generation:

```java
class GenerationContext {
    Long emId;          // Current EM being generated
    SM currentSM;       // Active SM (if any)
    CM currentCM;       // Active CM (if any)
    Instant simulatedTime; // Virtual time cursor
    int totalSMs;       // Total SMs to generate for this EM
    int completedSMs;   // SMs already completed
}
```

### 3. LiveEvent (`live/LiveEvent.java`)

Represents a broadcast event:

```java
public record LiveEvent(
    LiveEventType type,   // EM_CREATED, SM_CREATED, CM_CREATED, etc.
    Object data           // The entity (EM, SM, CM) or null for control events
) {}
```

**Event Types:**
| Type | Description |
|------|-------------|
| `EM_CREATED` | New EM started |
| `EM_UPDATED` | EM bounds updated |
| `SM_CREATED` | New SM started |
| `SM_UPDATED` | SM completed (endTime set) |
| `CM_CREATED` | New CM started |
| `CM_UPDATED` | CM completed (endTime set) |
| `GENERATION_STARTED` | Generation engine started |
| `GENERATION_STOPPED` | Generation engine stopped |
| `GENERATION_RESET` | All live data cleared |

### 4. LiveStatus (`live/LiveStatus.java`)

Provides generation status information:

```java
public record LiveStatus(
    boolean running,
    int speedMultiplier,
    int generatedEMCount,
    Long currentEMId,
    Long currentSMId,
    Long currentCMId
) {}
```

---

## Generation Flow

### EM Generation State Machine

```
┌─────────────────────────────────────────────────────────────────┐
│                      EM GENERATION FLOW                         │
│                                                                 │
│  ┌───────────┐                                                  │
│  │  START    │                                                  │
│  └─────┬─────┘                                                  │
│        │                                                        │
│        ▼                                                        │
│  ┌─────────────────┐    Creates EM with startTime = now         │
│  │  startNewEM()   │    endTime = null                          │
│  └────────┬────────┘    Broadcasts EM_CREATED                   │
│           │                                                     │
│           ▼                                                     │
│  ┌─────────────────┐    Creates SM with duration [5-15s]        │
│  │  startNewSM()   │    Broadcasts SM_CREATED                   │
│  └────────┬────────┘                                            │
│           │                                                     │
│           │ 70% probability                                     │
│           ▼                                                     │
│  ┌─────────────────┐    Creates CM starting 1-3s after SM       │
│  │  startNewCM()   │    Duration: 60-80% of remaining SM        │
│  └────────┬────────┘    May extend beyond SM (30% chance)       │
│           │             Broadcasts CM_CREATED                   │
│           │                                                     │
│           │ Scheduled by delay                                  │
│           ▼                                                     │
│  ┌─────────────────┐    Sets CM endTime                         │
│  │ endCurrentCM()  │    Broadcasts CM_UPDATED                   │
│  └────────┬────────┘                                            │
│           │                                                     │
│           │ Scheduled by delay                                  │
│           ▼                                                     │
│  ┌─────────────────┐    Sets SM endTime                         │
│  │ endCurrentSM()  │    Advances simulated time                 │
│  └────────┬────────┘    Broadcasts SM_UPDATED                   │
│           │                                                     │
│           │                                                     │
│     ┌─────┴─────┐                                               │
│     │More SMs?  │                                               │
│     └─────┬─────┘                                               │
│           │                                                     │
│    YES    │    NO                                               │
│    ┌──────┴──────┐                                              │
│    │             │                                              │
│    ▼             ▼                                              │
│ Loop to      ┌─────────┐    Sets EM endTime = last SM end       │
│ startNewSM() │ endEM() │    Broadcasts EM_UPDATED               │
│              └─────────┘    Removes context                     │
│                                                                 │
└─────────────────────────────────────────────────────────────────┘
```

### Time Calculation

The generator uses a **speed multiplier** to compress simulated time:

```
Real Delay (ms) = (Simulated Seconds × 1000) / Speed Multiplier
```

**Examples:**
| Speed | Simulated 5 seconds | Real Delay |
|-------|---------------------|------------|
| 1x    | 5 seconds           | 5000 ms    |
| 10x   | 5 seconds           | 500 ms     |
| 50x   | 5 seconds           | 100 ms     |

---

## SSE Real-Time Streaming

### Server-Side: SSE Emitter Management

```java
// LiveTimelineGenerator.java
private final CopyOnWriteArrayList<SseEmitter> emitters = new CopyOnWriteArrayList<>();

public SseEmitter subscribe() {
    SseEmitter emitter = new SseEmitter(0L);  // No timeout
    emitters.add(emitter);

    emitter.onCompletion(() -> emitters.remove(emitter));
    emitter.onTimeout(() -> emitters.remove(emitter));
    emitter.onError(e -> emitters.remove(emitter));

    return emitter;
}

private void broadcastEvent(LiveEvent event) {
    String json = objectMapper.writeValueAsString(event);
    for (SseEmitter emitter : emitters) {
        try {
            emitter.send(SseEmitter.event().data(json));
        } catch (Exception e) {
            emitters.remove(emitter);  // Remove dead emitters
        }
    }
}
```

### Client-Side: useLiveFeed Hook

```typescript
// hooks/useLiveFeed.ts
export function useLiveFeed(onEvent: (event: LiveEvent) => void) {
    useEffect(() => {
        const eventSource = new EventSource('/api/timeline/live/stream');

        eventSource.onmessage = (e) => {
            const event: LiveEvent = JSON.parse(e.data);
            onEvent(event);
        };

        eventSource.onerror = () => {
            eventSource.close();
            // Reconnect with exponential backoff
            setTimeout(reconnect, backoff);
        };

        return () => eventSource.close();
    }, [onEvent]);
}
```

### Reconnection Strategy

The frontend implements **exponential backoff** for SSE reconnection:

```
Initial delay: 1 second
Max delay: 30 seconds
Backoff factor: 2x

Attempt 1: 1s → Attempt 2: 2s → Attempt 3: 4s → ... → Max: 30s
```

---

## Frontend Event Handling

### State Update Pattern (App.tsx)

```typescript
const handleLiveEvent = (event: LiveEvent) => {
    switch (event.type) {
        case 'EM_CREATED':
            setEMs(prev => [...prev, event.data as EM]);
            break;

        case 'SM_CREATED':
            const newSM = event.data as SM;
            setEMs(prev => prev.map(em =>
                em.id === newSM.emId
                    ? { ...em, sms: [...em.sms, newSM] }
                    : em
            ));
            break;

        case 'CM_CREATED':
            const newCM = event.data as CM;
            setEMs(prev => prev.map(em => ({
                ...em,
                sms: em.sms.map(sm =>
                    sm.id === newCM.smId
                        ? { ...sm, cms: [...sm.cms, newCM] }
                        : sm
                )
            })));
            break;

        case 'SM_UPDATED':
        case 'CM_UPDATED':
        case 'EM_UPDATED':
            // Similar pattern - find and update the entity
            break;

        case 'GENERATION_RESET':
            loadEMs();  // Full reload
            break;
    }
};
```

### ConfigurableTimeline Dynamic Rendering

`ConfigurableTimeline` recomputes its time domain from `ems` and the current time (`useNow`, each second):

- The generator writes simulated time: it creates SMs and CMs with their planned end time, and an EM's simulated clock can run ahead of the wall clock. So the UI gives each item a phase relative to now (`phaseOf` in `frontend/src/timeFormat.ts`): scheduled (starts after now), running (start ≤ now < end, or no end) or done.
- While anything runs, the default window follows the last minute (1m); the operator can pick 5m, 15m, 1h or All.
- The live feed sends `EM_CREATED` before the first `SM_CREATED`, so an EM can briefly have no SMs. The timeline and ledger then use the EM's own start and end times.

---

## Configuration & Constants

### Generation Constants

| Constant | Value | Description |
|----------|-------|-------------|
| `MIN_SM_DURATION_SECONDS` | 5 | Minimum SM duration |
| `MAX_SM_DURATION_SECONDS` | 15 | Maximum SM duration |
| `MIN_SMS_PER_EM` | 2 | Minimum SMs per EM |
| `MAX_SMS_PER_EM` | 4 | Maximum SMs per EM |
| `CM_PROBABILITY` | 0.7 | Chance of CM in each SM |
| `CM_EXTEND_PROBABILITY` | 0.3 | Chance CM extends beyond SM |
| `NEW_EM_INTERVAL_SECONDS` | 8 | Interval between new EMs |
| `DEFAULT_SPEED_MULTIPLIER` | 10 | Default time compression |
| `MAX_SPEED_MULTIPLIER` | 100 | Maximum speed |

### Duration Calculations

```
SM Duration: random(5, 15) seconds
CM Start: SM start + random(1, 3) seconds
CM Duration: random(60%, 80%) of remaining SM time
CM Extension: If probability(30%), extend by random(2, 5) seconds
```

---

## PlantUML Diagrams

### Sequence Diagram: Live Generation Flow

```plantuml
@startuml live_generation_sequence
!theme plain

title Live Timeline Generation - Complete Flow

actor Client
participant "LiveTimelineController" as Controller
participant "LiveTimelineGenerator" as Generator
participant "ScheduledExecutor" as Scheduler
participant "TimelineService" as Service
participant "SSE Emitter" as SSE
database "H2 Database" as DB

== Initialization ==
Client -> Controller: POST /live/start
Controller -> Generator: start()
Generator -> Generator: Set running = true
Generator --> SSE: broadcast(GENERATION_STARTED)
SSE --> Client: event: GENERATION_STARTED

== EM Creation (repeats every 8s) ==
Generator -> Generator: startNewEM()
Generator -> Service: createEM("EMn")
Service -> DB: INSERT EM
Service --> Generator: EM entity
Generator --> SSE: broadcast(EM_CREATED, em)
SSE --> Client: event: EM_CREATED

== SM Generation ==
Generator -> Generator: startNewSM()
Generator -> Service: createSM(emId, times)
Service -> DB: INSERT SM
Service --> Generator: SM entity
Generator --> SSE: broadcast(SM_CREATED, sm)
SSE --> Client: event: SM_CREATED

== Optional CM (70% chance) ==
alt CM Generated
    Generator -> Generator: startNewCM()
    Generator -> Service: createCM(smId, times)
    Service -> DB: INSERT CM
    Service --> Generator: CM entity
    Generator --> SSE: broadcast(CM_CREATED, cm)
    SSE --> Client: event: CM_CREATED

    Generator -> Scheduler: schedule(endCurrentCM, delay)
    note right: delay = cmDuration / speedMultiplier

    Scheduler -> Generator: endCurrentCM()
    Generator -> Service: updateCM(endTime)
    Service -> DB: UPDATE CM
    Generator --> SSE: broadcast(CM_UPDATED, cm)
    SSE --> Client: event: CM_UPDATED
end

== SM Completion ==
Generator -> Scheduler: schedule(endCurrentSM, delay)
Scheduler -> Generator: endCurrentSM()
Generator -> Service: updateSM(endTime)
Service -> DB: UPDATE SM
Generator --> SSE: broadcast(SM_UPDATED, sm)
SSE --> Client: event: SM_UPDATED

alt More SMs needed
    Generator -> Generator: startNewSM() [loop]
else All SMs complete
    Generator -> Generator: endEM()
    Generator -> Service: updateEM(endTime)
    Service -> DB: UPDATE EM
    Generator --> SSE: broadcast(EM_UPDATED, em)
    SSE --> Client: event: EM_UPDATED
end

== Stop Generation ==
Client -> Controller: POST /live/stop
Controller -> Generator: stop()
Generator -> Generator: Set running = false
Generator -> Scheduler: shutdownNow()
Generator --> SSE: broadcast(GENERATION_STOPPED)
SSE --> Client: event: GENERATION_STOPPED

@enduml
```

### State Diagram: Generation Context Lifecycle

```plantuml
@startuml generation_context_state
!theme plain

title Generation Context State Machine

[*] --> Idle : Application Start

Idle --> CreatingEM : start() called
CreatingEM : Create EM entity
CreatingEM : Initialize context
CreatingEM : Set totalSMs = random(2,4)

CreatingEM --> CreatingSM : startNewSM()
CreatingSM : Create SM with duration
CreatingSM : completedSMs++

CreatingSM --> WaitingForCM : 70% probability
CreatingSM --> WaitingForSMEnd : 30% probability

WaitingForCM --> CreatingCM : Delay passed
CreatingCM : Create CM entity
CreatingCM : Schedule CM end

CreatingCM --> WaitingForCMEnd : CM created

WaitingForCMEnd --> CMEnding : CM duration elapsed
CMEnding : Update CM endTime
CMEnding : Broadcast CM_UPDATED

CMEnding --> WaitingForSMEnd : CM completed

WaitingForSMEnd --> SMEnding : SM duration elapsed
SMEnding : Update SM endTime
SMEnding : Advance simulatedTime
SMEnding : Broadcast SM_UPDATED

SMEnding --> CreatingSM : completedSMs < totalSMs
SMEnding --> EndingEM : completedSMs == totalSMs

EndingEM : Update EM endTime
EndingEM : Remove context from map
EndingEM : Broadcast EM_UPDATED

EndingEM --> Idle : Context removed

Idle --> [*] : stop() called

@enduml
```

### Component Diagram: Live Generation System

```plantuml
@startuml live_generation_components
!theme plain

title Live Generation System Components

package "Backend (Spring Boot)" {
    component [LiveTimelineController] as Controller
    component [LiveTimelineGenerator] as Generator
    component [TimelineService] as Service
    component [Repositories] as Repos
    database "H2 Database" as DB

    component [ScheduledExecutorService] as Executor
    component [SseEmitter Pool] as SSEPool
}

package "Frontend (React)" {
    component [App.tsx] as App
    component [useLiveFeed Hook] as Hook
    component [LiveControlPanel] as Panel
    component [ConfigurableTimeline] as Graph
}

cloud "HTTP" as HTTP

Controller --> Generator : start/stop/status
Generator --> Service : CRUD operations
Generator --> Executor : Schedule tasks
Generator --> SSEPool : Broadcast events
Service --> Repos : Data access
Repos --> DB : SQL

Controller --> HTTP : REST API
SSEPool --> HTTP : SSE Stream

HTTP --> App : Events & API
App --> Hook : Subscribe to events
App --> Panel : Control generation
App --> Graph : Render timeline
Hook --> App : Event callbacks

@enduml
```

### Activity Diagram: Event Handling in Frontend

```plantuml
@startuml frontend_event_handling
!theme plain

title Frontend Event Handling Flow

start
:Receive SSE Event;
:Parse JSON to LiveEvent;

switch (event.type)
case (EM_CREATED)
    :Add new EM to state array;
    :setEMs([...prev, newEM]);

case (SM_CREATED)
    :Find parent EM by emId;
    :Add SM to EM's sms array;
    :setEMs with updated EM;

case (CM_CREATED)
    :Find parent SM by smId;
    :Add CM to SM's cms array;
    :setEMs with nested update;

case (EM_UPDATED)
    :Find EM by id;
    :Update EM properties;
    :setEMs with updated EM;

case (SM_UPDATED)
    :Find EM containing SM;
    :Update SM within EM;
    :setEMs with nested update;

case (CM_UPDATED)
    :Find SM containing CM;
    :Update CM within SM;
    :setEMs with deep update;

case (GENERATION_RESET)
    :Trigger full reload;
    :loadEMs() from API;

case (GENERATION_STARTED)
case (GENERATION_STOPPED)
    :Update status display;
endswitch

:Refresh live status;
:loadLiveStatus();

:ConfigurableTimeline re-renders;
note right
  React detects ems state change
  useEffect recalculates bounds
  SVG updates with new data
end note

stop

@enduml
```

---

## API Reference

### REST Endpoints

| Method | Endpoint | Description |
|--------|----------|-------------|
| `POST` | `/api/timeline/live/start` | Start live generation |
| `POST` | `/api/timeline/live/stop` | Stop live generation |
| `POST` | `/api/timeline/live/reset` | Stop and delete all live data |
| `GET` | `/api/timeline/live/status` | Get current generation status |
| `PUT` | `/api/timeline/live/speed` | Set speed multiplier (1-100) |
| `GET` | `/api/timeline/live/stream` | SSE event stream |

### Request/Response Examples

**Start Generation:**
```http
POST /api/timeline/live/start
Content-Type: application/json

Response: 200 OK
```

**Get Status:**
```http
GET /api/timeline/live/status

Response:
{
    "running": true,
    "speedMultiplier": 10,
    "generatedEMCount": 3,
    "currentEMId": 15,
    "currentSMId": 42,
    "currentCMId": 28
}
```

**Set Speed:**
```http
PUT /api/timeline/live/speed
Content-Type: application/json

{ "speed": 25 }

Response: 200 OK
```

**SSE Stream Events:**
```
event: message
data: {"type":"EM_CREATED","data":{"id":1,"name":"EM1","startTime":"2026-01-27T10:00:00Z"}}

event: message
data: {"type":"SM_CREATED","data":{"id":1,"emId":1,"name":"SM1","startTime":"2026-01-27T10:00:00Z"}}
```

---

## Key Implementation Files

| File | Purpose |
|------|---------|
| `src/main/java/com/kk/timeline/live/LiveTimelineGenerator.java` | Core generation engine |
| `src/main/java/com/kk/timeline/live/LiveEvent.java` | Event model |
| `src/main/java/com/kk/timeline/live/LiveEventType.java` | Event type enum |
| `src/main/java/com/kk/timeline/live/LiveStatus.java` | Status record |
| `src/main/java/com/kk/timeline/controller/LiveTimelineController.java` | REST endpoints |
| `frontend/src/hooks/useLiveFeed.ts` | SSE subscription hook |
| `frontend/src/components/LiveControlPanel.tsx` | Control UI |
| `frontend/src/App.tsx` | Event handling logic |

---

## Performance Considerations

| Aspect | Characteristic | Notes |
|--------|----------------|-------|
| SSE Connections | `CopyOnWriteArrayList` | Thread-safe, O(n) iteration |
| Broadcast | O(c) where c = clients | Linear per event |
| State Updates | Immutable (React) | Triggers minimal re-renders |
| Thread Pool | 10 threads | Supports ~10 concurrent EMs |
| Memory | In-memory H2 | Not production-ready |

---

## Troubleshooting

| Issue | Cause | Solution |
|-------|-------|----------|
| Events not received | SSE disconnected | Check browser console, reload |
| Slow generation | Low speed multiplier | Increase via control panel |
| Jumpy timeline | Frequent re-renders | Use React.memo for optimization |
| Memory growth | Too many emitters | Emitters auto-cleanup on disconnect |

---

**Last Updated:** 2026-01-27
**Version:** 1.0
