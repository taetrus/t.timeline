# Timeline Viewer: The Story of a Real-Time AI-Powered Visualization System

*A deep dive into how we built a timeline tracking system that lets AI understand and manipulate time-bound hierarchies*

---

## What Is This Thing, Anyway?

Imagine you're running a factory floor with multiple production runs happening simultaneously. Each run (let's call it an "EM") goes through stages (think "processing", "quality check", "packaging" - we call these "SMs"). During each stage, machines might be running in different modes (these are "CMs"). You need to:

1. **See** what's happening right now
2. **Query** historical data naturally ("What was happening at 10:30 AM?")
3. **Watch** new events stream in live

This project is exactly that - a real-time timeline visualization system where an AI assistant can answer questions about your data using natural language. "Show me all the SMs for EM1" just works.

But here's the cool part: the AI doesn't just search a database. It has **tools** - actual functions it can call to query, create, update, and delete timeline data. It's like giving ChatGPT direct access to your database, but in a controlled, type-safe way.

---

## The Technical Architecture (Without the Boring Parts)

### The Three-Layer Sandwich

```
┌─────────────────────────────────────────────┐
│           FRONTEND (React + TypeScript)      │
│  - Timeline visualization (SVG)              │
│  - Chat panel for AI queries                 │
│  - Live event streaming                      │
└─────────────────────┬───────────────────────┘
                      │
                      │ REST API + SSE
                      │
┌─────────────────────▼───────────────────────┐
│           BACKEND (Spring Boot)              │
│  - AI service with tool calling             │
│  - MCP server (Model Context Protocol)      │
│  - Live generation engine                   │
└─────────────────────┬───────────────────────┘
                      │
                      │ JPA
                      │
┌─────────────────────▼───────────────────────┐
│           DATABASE (H2 In-Memory)            │
│  - EMs, SMs, CMs tables                     │
│  - Indexed for time-range queries           │
└─────────────────────────────────────────────┘
```

### The Domain Model: A Hierarchy of Time

Think of it like Russian nesting dolls, but with time:

```
EM (Entity/Machine) - "Production Run #1"
├── SM (Stage/State) - "Processing" (10:00 - 10:15)
│   ├── CM (Concurrent Mode) - "High Speed" (10:02 - 10:12)
│   └── CM (Concurrent Mode) - "Quality Check" (10:08 - 10:14)
├── SM - "Cooling" (10:15 - 10:25)
└── SM - "Packaging" (10:25 - 10:35)
```

**The rules that keep things sane:**
- SMs within an EM **cannot overlap** (you can't be in "Processing" and "Packaging" at the same time)
- CMs within an SM **can overlap with each other** but not with other CMs in the same SM
- CMs **must start after** their parent SM starts
- CMs **can extend beyond** their parent SM (surprising, but intentional - real-world machines don't always respect stage boundaries)

---

## The AI Integration: Where It Gets Interesting

### The Problem We Solved

Traditional chatbots are dumb. They can only respond with text. We wanted an AI that could:
1. **Query** our database ("How many EMs are there?")
2. **Modify** data ("Create a new SM for EM1")
3. **Remember** conversation context ("Tell me more about that one")
4. **Configure** the UI ("Highlight SM3 in red")

### The Solution: Spring AI Tool Calling

Spring AI (version 1.1.2) lets you define "tools" that the LLM can call. It's like giving the AI a set of remote controls:

```java
@Tool(name = "getEMByName", description = "Find an EM by its name")
public EMDTO getEMByName(
    @ToolParam(description = "The EM name (e.g., 'EM1')") String name
) {
    return EMDTO.from(timelineService.getEMByName(name)
        .orElseThrow(() -> new IllegalArgumentException("Not found: " + name)));
}
```

When a user asks "Show me EM1", the LLM:
1. Sees the available tools
2. Realizes "I need `getEMByName` with `name='EM1'`"
3. Calls the function
4. Gets the data back
5. Formulates a human-readable response

**We have 37 tools** covering everything from basic queries to complex filtering and visualization configuration.

### The Session Trick

AI doesn't naturally remember conversations. We fixed that:

```
User: "Show me EM1"
AI: "EM1 has 3 SMs: SM1, SM2, SM3..."

User: "What about the first one?"  <-- "first one" refers to SM1
AI: "SM1 runs from 10:00 to 10:15..."  <-- AI remembers context!
```

How? We store conversation history in a `ConcurrentHashMap`:
- Each session gets a UUID
- Max 20 messages (FIFO when exceeded)
- 30-minute TTL with automatic cleanup
- Thread-safe for concurrent requests

### The OpenRouter Headache (And How We Fixed It)

We use OpenRouter to access various LLMs. But OpenRouter has a quirk: it requires `HTTP-Referer` and `X-Title` headers on every request. Without them? HTTP 405.

The problem: Spring AI uses RestClient internally. We can't modify its requests directly.

The solution: Spring's `RestClientCustomizer` pattern:

```java
@Bean
public RestClientCustomizer openRouterHeaders() {
    return builder -> {
        builder.defaultHeader("HTTP-Referer", "https://github.com/timeline-viewer");
        builder.defaultHeader("X-Title", "Timeline Viewer");
    };
}
```

This customizer gets applied to **all** RestClient instances, including the one Spring AI creates internally. Magic.

---

## The Live Generation Engine: Real-Time Made Easy

### What It Does

The `LiveTimelineGenerator` creates EMs, SMs, and CMs in real-time, simulating a live production environment:

1. Every 8 seconds, spawn a new EM
2. Each EM gets 2-4 SMs with random durations (5-15 seconds)
3. 70% of SMs get CMs
4. 30% of CMs extend beyond their parent SM

### The Speed Multiplier

Real-time is boring. So we added a **speed multiplier**:

```
Real Delay = Simulated Duration / Speed Multiplier
```

At 10x speed, a 5-second simulated SM completes in 500ms real time. You can watch hours of "production" in minutes.

### Server-Sent Events (SSE)

How do we push updates to the browser? Polling is wasteful. WebSockets are overkill.

**SSE** is perfect:
- One-way (server → client)
- Automatic reconnection
- Works through proxies
- Native browser support

```java
private void broadcastEvent(LiveEvent event) {
    for (SseEmitter emitter : emitters) {
        try {
            emitter.send(SseEmitter.event().data(objectMapper.writeValueAsString(event)));
        } catch (Exception e) {
            emitters.remove(emitter);  // Dead connection, remove it
        }
    }
}
```

The frontend uses `EventSource` with exponential backoff reconnection. If the connection drops, it retries at 1s, 2s, 4s, ... up to 30s max.

---

## The MCP Server: Standards Matter

### What is MCP?

**Model Context Protocol** is an emerging standard for AI tools. Instead of every app inventing its own tool format, MCP defines:

- **Tools**: Functions the AI can call
- **Resources**: Read-only data endpoints
- **Prompts**: Pre-defined prompt templates

We implemented a full MCP server using Spring AI's MCP Boot Starter (`spring-ai-starter-mcp-server-webmvc`).

### Why Bother?

Because now any MCP-compatible client can use our timeline system:
- Claude Desktop
- Custom AI agents
- Other applications

We expose:
- **37 tools** (same as the chat interface - reuse via `@Tool` annotations)
- **4 resources + 8 resource templates** (`timeline://ems`, `timeline://em/name/{name}`, etc.)
- **8 prompts** (`analyze-em`, `compare-ems`, `timeline-summary`, etc.)

### The SSE Transport

MCP communicates over SSE (Server-Sent Events):
- `GET /sse` → Returns an `endpoint` event with session URL
- `POST /mcp/message?sessionId=xxx` → JSON-RPC message handler

The client must **keep the SSE connection alive** while sending requests — responses come back as SSE `message` events, not HTTP response bodies. Think of it like a walkie-talkie: you open the radio channel (SSE), then send your messages (POST), and hear responses through the radio (SSE events).

```json
// Request (POST to /mcp/message?sessionId=xxx)
{"jsonrpc": "2.0", "method": "tools/call", "params": {"name": "getEMByName", "arguments": {"name": "EM1"}}, "id": 1}

// Response (arrives via SSE, NOT the HTTP response)
{"jsonrpc": "2.0", "result": {"content": [{"type": "text", "text": "{\"id\":1,\"name\":\"EM1\"...}"}]}, "id": 1}
```

### How the Autoconfigure Magic Works

Spring AI's MCP boot starter auto-discovers three types of beans:

| Bean Type | What it does | How we define them |
|-----------|-------------|-------------------|
| `ToolCallbackProvider` | Registers tools | `MethodToolCallbackProvider` scanning `@Tool` methods |
| `List<SyncResourceSpecification>` | Registers static resources | `@Bean` returning a `List` |
| `List<SyncResourceTemplateSpecification>` | Registers URI-templated resources | `@Bean` returning a `List` |
| `List<SyncPromptSpecification>` | Registers prompts | `@Bean` returning a `List` |

**Critical gotcha:** The autoconfigure uses `ObjectProvider<List<T>>` for resources and prompts. This means you MUST return a `List<T>` bean, not individual `T` beans. If you define 12 separate `@Bean SyncResourceSpecification` methods, Spring sees 12 beans of the wrong type and the autoconfigure sees zero.

Also, you MUST explicitly enable capabilities in `application.yml`:

```yaml
spring.ai.mcp.server:
  capabilities:
    tool: true
    resource: true
    prompt: true
    completion: true
```

Without these, the autoconfigure silently skips registration even when beans exist. This is the kind of bug that makes you stare at logs for an hour because the startup says "Registered resources: 4" but clients get empty lists.

### The @McpTool Annotations That Don't Exist (Yet)

You might see `@McpTool`, `@McpResource`, `@McpPrompt` in Spring AI docs. Don't be fooled — in version 1.1.2, these annotations live in a **separate community project** ([spring-ai-community/mcp-annotations](https://github.com/spring-ai-community/mcp-annotations)) under `org.springaicommunity`, NOT in Spring AI core. The `spring-ai-mcp-annotations` jar contains scanner infrastructure (the engine) but not the actual annotation interfaces (the steering wheel).

The bean-based approach we use is the canonical way in Spring AI 1.1.2. It works perfectly — your `@Tool` methods serve double duty for both the AI chat and MCP clients.

---

## Lessons Learned (The Hard Way)

### 1. The Read Lock Upgrade Disaster

Java's `ReentrantReadWriteLock` does NOT allow upgrading from read to write lock. We tried:

```java
readLock.lock();
try {
    if (needsModification) {
        writeLock.lock();  // DEADLOCK! You're still holding readLock
    }
} finally {
    readLock.unlock();
}
```

Fix: Release read lock before acquiring write lock, or use different synchronization.

### 2. The "Entity Not Found by Name" Mystery

Users kept saying "Show me E1" and getting "Entity not found". Why?

We had tools like `getEMById(Long id)` but users were passing **names**, not IDs. The AI was trying to parse "E1" as a number.

Fix: Add name-based lookup tools (`getEMByName`) and mark them as PREFERRED in descriptions.

### 3. The Invisible UI Elements

After refresh, some timeline elements didn't show up. The data was there, but not rendered.

Root cause: Race condition between SSE events and initial data load. Events arrived before the component was ready.

Fix: Ensure initial load completes before subscribing to SSE events.

### 4. Time Input Flexibility

Users type times in many formats:
- "10:30"
- "10:30:00"
- "2026-01-27T10:30:00Z"
- "in 5 minutes"

We built a flexible time parser that handles all common formats, with smart defaults (today's date if not specified).

### 5. The MCP "Empty List" Mystery

After implementing the MCP server, tools worked perfectly but resources and prompts always returned empty — even though startup logs said "Registered resources: 4".

Three bugs combined:
1. **Wrong bean shape**: We had 12 individual `@Bean SyncResourceSpecification` methods. The autoconfigure expects `@Bean List<SyncResourceSpecification>`. The `ObjectProvider<List<T>>` injection doesn't collect individual beans of type `T` into a list — it looks for beans that ARE lists.
2. **Missing capabilities config**: Without `capabilities.resource: true` in YAML, the autoconfigure skips resource registration entirely. No error, no warning. Silent nothing.
3. **Testing was wrong**: We tested with Python `urllib`, but our SSE parser didn't distinguish `event:endpoint` from `event:message`. Responses were getting mixed with the session URL event.

The fix: consolidate individual beans into list-returning beans, add capabilities config, and test with a proper SSE client.

**Lesson**: When a framework "discovers" beans, always check the EXACT type signature it expects. `ObjectProvider<T>`, `ObjectProvider<List<T>>`, and `List<T>` are completely different injection patterns.

### 6. The 30-Second Timeout

LLM calls can be slow. Really slow. Especially with tool calling.

- OpenRouter: 30-second timeout (cloud is faster)
- LMStudio: 60-second timeout (local models need more time)

Set these in `application-{profile}.yml`.

### 7. The Free Model That Vanished (Twice)

We left the project alone for nine months. When we came back, every chat answer was the same error: *"stepfun/step-3.5-flash:free is no longer available on OpenRouter: no provider serves this model anymore."*

The code was fine. All tests passed and the frontend built cleanly. The **config** had rotted. A free model is like a pop-up shop: it is there one season and then a different shop is in its place. This had already happened once: the earlier default, `xiaomi/mimo-v2-flash:free`, went the same way.

Swapping in another free model would only reset the clock. So we switched the default to `openrouter/free`. It is not a model. It is OpenRouter's router, and it picks an available free model for each request. Think of it as "take me to any open shop" rather than an address that can go dark.

The trade-off: the model behind the router can change from one request to the next, so answer quality can vary. To pin a model, set `OPENAI_MODEL`. To find candidates, call `GET /api/models` and filter for `isFree` and `supportsTools`.

How we checked it: we did not trust the model list. For each candidate we sent *"Create an EM named X, then tell me how many EMs exist,"* then queried the database to confirm that X really existed. This test catches a model that claims to call a tool but does not.

**Lesson**: Everything the app depends on can rot, not only the code. Free external dependencies rot fastest. Point at something stable (here, a router), and keep a quick end-to-end test that shows the real thing works.

### 8. Docs Drift Quietly

On the same return trip, `CLAUDE.md` claimed 29 tools (the real number was 37). It listed a deleted `ToolCallbackConfig.java`, promised 8 sample EMs (seeding has been off since the live feed arrived), and linked six docs that no longer existed. Nothing failed, so nobody noticed.

**Lesson**: Take the numbers from the running system, not from memory. The startup log says `Registered tools: 37`, so the doc says 37.

### 9. The Redesign: From Grey Dashboard to Railway Timetable

The old UI was the default look of every admin panel: grey cards, one amber accent, system font. It worked, but nothing in it said *timeline*. So we asked a better question: what do people who watch time-bound things all day already read well? The answer was a **railway timetable**. Each EM is a service, each SM is a stop, and the selected EM reads like the printed sheet on a platform: Stop, Arr, Dep, Dur.

That one metaphor made many decisions for us:

- **Yellow means "running", and nothing else.** On a departures board, the lit line is the train that is moving. If yellow also decorated buttons and headings, the operator's eye would have nowhere to land.
- **Red means "now".** One red line is the only thing on the board that moves across it.
- **Times are in a monospace font**, so `14:57:21` and `14:57:32` line up digit by digit, like a printed timetable.

We picked the direction on a live "decision page" that showed design cards side by side. It first showed grey placeholders instead of designs. The page treated files written *before* each refresh as stale, so every sketch had to be re-touched after each update. The same rule applies anywhere: when a tool shows something odd, check what it counts as "fresh" before you blame the content.

**Lesson**: A strong metaphor is a design tool, not decoration. It answers questions ("what colour is a running SM?") before anyone asks them.

### 10. "Completed" Services That Had Not Happened Yet

The first live screenshot looked calm: lots of navy (completed) bars, almost no yellow. Wrong. The live generator writes **simulated time**: it creates an SM with its *planned* end time already filled in, and an EM's simulated clock can run ahead of the wall clock. Our rule "has an end time = completed" painted the future as the past.

The fix was a real timetable concept: **phase**. An item is *scheduled* if it starts after now, *running* if start ≤ now < end, and *done* after that. Running bars are yellow up to the now-line, then an outline to the planned end, exactly like a board that shows a train's expected arrival.

**Lesson**: A `null` check is not a business rule. Ask what the data *means* (here: "planned end", not "actual end") before you turn it into colour.

### 11. The Crash That Only Happened Between Two Events

The mobile screenshot came back completely empty. The console said `RangeError: Invalid time value`. The live feed sends `EM_CREATED` a few milliseconds *before* the first `SM_CREATED`. For that moment, an EM has no SMs, its end time was computed as `-Infinity`, and formatting that date threw. One bad row unmounted the whole React app.

A REST snapshot never showed it: by the time you ask, the SM already exists. Only the live stream has the in-between state.

We fixed it at the root (an EM with no SMs uses its own times) and made the clock formatter show "—" for an invalid time instead of throwing.

**Lesson**: Event streams have in-between states that snapshots never show. Display helpers should be total: a formatter that can take the page down is a liability.

### 12. The Assistant That Repainted the Board Green

After the first AI command ("highlight EM434") the timetable turned green and orange. Every display-config tool returns `DisplayConfig.defaults()`, a full set of colours (`#7fb069` green SMs, `#e07b53` orange CMs). The old UI used those same colours, so the bug was invisible for months. The new palette exposed it.

The frontend now treats a value that equals the backend default as "not set" (`withoutBackendDefaults` in `types.ts`). The AI can still pick a colour on purpose. Then we found a second problem: EM434 was outside the 1-minute window, so the highlight dimmed everything and showed nothing. Now an AI highlight or filter switches to *All* and scrolls the first target into view.

**Lesson**: When you change one side of a contract, old defaults on the other side surface as bugs. And "it worked" is not "it showed the user what they asked for". Check that the result is on screen.

### 13. A Screenshot Is Evidence, Not Proof

The design reviewer refused our first captures: the "1440×900" image was 8355 pixels tall, with the ledger repeated eleven times. The capture tool had grown the window to the full page, and the `100vh` shell grew with it. The page itself never scrolled (we measured `scrollHeight` = 900). The reviewer was right to refuse. Its "the feed says STOPPED" remark also found a real bug: before the first status arrived, the panel claimed *Stopped* and offered *Start*. Now it says *Checking…* until it knows.

**Lesson**: Check your evidence before you argue from it, and say "I don't know yet" in the UI instead of guessing.

### 14. What a Fresh Pair of Eyes Found

A reviewer who had not watched the build came back with eight fixes. None of them was a crash; all of them were things we had stopped seeing:

- **Yellow had leaked.** Focus rings, links, the checkbox tick and the text cursor were all signal yellow. Each one was harmless alone, but together they diluted "yellow = running". We moved them to cream.
- **The board was too roomy.** Rows were 76px tall, so a 1440×900 screen showed 9 services. At about 51px it shows 14. On an operations screen, density is a feature.
- **The keyboard had 600 stops.** Every bar was its own Tab stop. Now the graph is one stop, and arrow keys move inside it (a "roving tabindex"), plus a "Skip to timetable" link.
- **The ledger stated a plan as a fact.** A running stop showed its planned departure as if it had happened. Now DEP shows "—" until the stop departs, and DUR counts up: `4s/13s`.

**Lesson**: The person who built it is the worst judge of it. Ask for a review from someone without your context, give them the evidence, and act on what they find.

### 15. Don't Make the Model Retype What You Already Have

Sometimes "highlight EM434" showed a lump of raw JSON in the chat, and the timeline did not move. The cause was a game of telephone. The `highlightTimelineElements` tool built a perfect config object, and then the system prompt asked the model to *copy* that JSON into its reply between `CONFIG_START` and `CONFIG_END`. The backend parsed the copy. A strong model copies it faithfully. A free model "tidied" it: it flattened the display settings to the top level, and Jackson refused it. On failure the parser returned the whole reply, block and all. Worse, that raw reply went into the chat history, so the next turn saw it as an example to follow.

The fix stops the copying. Spring AI has a `ToolContext`: a side channel from your code to your tools that the model never sees. Each chat request now puts a small `ConfigCapture` box in it. Every config tool drops its result in the box, and the service takes the config from the box, not from the model's prose. A leftover marker block is cut out of the reply even when it does not parse, and the history keeps only the clean text. We wrote the test first, and it failed exactly as the real app did (no config, raw block in the reply). Then we fixed the code and watched the test pass.

One trap: Spring AI throws if a method that wants a `ToolContext` gets an empty one. The MCP server always passes a context (with its own exchange in it), so the tools only check for their key and quietly skip the box over MCP. A test pins that too.

**Lesson**: An LLM is a lossy channel. If your code already has the exact data, pass it in code. Use the model for the words, not as a copy machine. And clean what you put in the history, because the model learns from its own past replies.

### 16. Measure, Then Fix: What the Audit Found

An `/impeccable audit` scored the redesign 17/20. No blockers, but three real problems hid in plain sight.

**The board redrew itself for nothing.** Moving the mouse over the timeline cost about 13 ms of JavaScript per move, most of a 16 ms frame. Every mouse move stored the pointer position in React state, and that redrew all ~1,000 bars. The clock did the same once a second, even for services that had finished minutes ago. The fix has three parts. Each EM row became a memoized `EMRow`. A completed row ignores the clock, because its picture cannot change any more. And the tooltip now reads the hovered item from a `data-path` attribute instead of from state. Measured on the same data before and after: hover dropped from 13.3 to 2.5 ms per move, and idle work from 36 to 12.5 ms per second. One subtle trap: the time domain was a new object every second, even when its numbers had not changed, and that alone would have defeated the memo. Now the old object is kept while the bounds are the same.

**Touch users could not see the details.** The tooltip and the marker worked only with a mouse (hover and double-click). On a phone, a tap now pins the tooltip at the tap, with Set marker, Clear marker and Close buttons. A second phone bug appeared during the test: a tapped button stayed "hovered", because touch browsers keep `:hover` on the last thing you tapped. Button hover styles now apply only under `@media (hover: hover)`.

**The text ignored the user's font setting.** Every font size was in px. A person who sets their browser to large text got the same tiny text. Text is now in rem. The breakpoints are in em and the side columns in rem, so at large text the layout moves to the stacked arrangement instead of clipping. The graph's SVG labels stay in px on purpose, because the bars around them are measured in px. We tested with the browser's real default-font setting (Chrome DevTools `Page.setFontSizes`): at 16px nothing changed, at 20px the ledger moves under the graph, at 32px it is one scrolling column.

**Lesson**: Measure before you optimize, and measure the same thing after. A memo is only as good as the stability of its inputs. And test the inputs your users actually have: fingers, large fonts, not only your own mouse and screen.

**Round two: the measurement that lied.** A second audit scored 19/20 and found one more cost: in the *All* view while the feed runs, the right edge of the time scale follows the clock, so every bar moves every second and the memo cannot help. The fix was to draw only the rows you can see, plus ten above and below. The row with the keyboard focus always stays drawn, so Tab and the arrow keys never fall into a hole.

Then the numbers went wild: 12.6 ms per second with the fix *off*, 289 ms with it *on*. The fix had not made things 20 times worse. The live feed was running at 50× speed, and its bursts of events were what the stopwatch measured. We stopped the feed and used the 1h window instead, which also moves the time scale every second but has no other traffic. On the same 350 EMs, twice each: about 77 ms per second with culling off, about 37 ms with it on. The cost of drawing rows no longer grows with the number of EMs.

**Lesson**: Before you trust a benchmark, remove everything else that moves. A noisy measurement can "prove" anything.

### 17. "Can We Deploy It to GitHub?"

The short answer was "half of it". GitHub Pages serves static files: the React build would load, then every `/api` call would fail, because nothing runs the Spring Boot backend. The OpenRouter key also cannot live in a frontend that anyone can download. So we chose GitHub Codespaces: a cloud dev box that GitHub runs, with the whole app inside it.

The recipe is one file, `.devcontainer/devcontainer.json`. It names the box (Java 21 plus Node 22), downloads dependencies, starts both servers when you open the codespace, and asks for the `OPENAI_API_KEY` secret.

The first test codespace showed a blank: both ports refused connections. We could not even read the logs, so step one was to add an SSH server to the box. Then the creation log spoke: "exit code 126", permission denied. `mvnw` was stored in git as a plain file, not a program. On the Mac, git had `core.fileMode=false`, so the executable bit never made it into the repository. Every fresh Linux clone got a `mvnw` it could not run. One `git update-index --chmod=+x` fixed that.

The second test failed more quietly. The start script ran and printed its message, yet no server process remained, and the frontend log file never appeared. Codespaces had stopped the background processes the moment the start command returned. Not even `nohup` plus `setsid` survived. The same script, run by hand over SSH, worked perfectly. So we did what GitHub's own Codespaces templates do: start the servers in `postAttachCommand`, which runs them in terminals when you open the codespace.

**Lesson**: When a remote box fails, first make it observable, then read the log, then fix the one thing it names. And when a platform has a documented way to run a long-lived process, use it; fighting its process cleanup with shell tricks loses.

One trap came from the Tailscale work two days earlier. Vite refuses requests for host names it does not know, with an HTTP 403 "Blocked request". A codespace serves the app at an address like `name-3000.app.github.dev`, so we added `.app.github.dev` next to `.ts.net` in `allowedHosts`, and checked that an unknown host still gets 403.

**Lesson**: "Deploy" means "where does each part run?" A static host cannot run a server, and a secret cannot ride in the browser. And each new address in front of a dev server, whether a VPN, a tunnel or a cloud proxy, is a new host name that the server must accept.

---

## Best Practices We Discovered

### 1. Declarative Tools > Manual Registration

Spring AI 1.1.2's `@Tool` annotation is magical:

```java
@Tool(name = "myTool", description = "Does something useful")
public Result myTool(@ToolParam(description = "Input") String input) {...}
```

No manual registration needed. The `MethodToolCallbackProvider` scans and registers automatically.

### 2. DTOs for AI Responses

Don't return JPA entities to the AI. They have lazy-loaded collections, bidirectional references, and other nightmares.

Create clean DTOs:

```java
public record EMDTO(Long id, String name, Instant startTime, Instant endTime) {
    public static EMDTO from(EM em) {
        return new EMDTO(em.getId(), em.getName(), em.getStartTime(), em.getEndTime());
    }
}
```

### 3. Conditional Bean Configuration

Use Spring profiles to switch providers:

```java
@Bean
@ConditionalOnProperty(name = "app.openrouter.enabled", havingValue = "true")
public RestClientCustomizer openRouterHeaders() {...}
```

Now OpenRouter headers are only added when using OpenRouter, not LMStudio.

### 4. Immutable React State

Never mutate state directly:

```javascript
// BAD
ems[0].sms.push(newSM);
setEMs(ems);

// GOOD
setEMs(prev => prev.map(em =>
    em.id === newSM.emId
        ? { ...em, sms: [...em.sms, newSM] }
        : em
));
```

React detects changes by reference. Mutation = no re-render.

### 5. Log Everything Important

Every tool invocation gets logged:

```java
log.info("Tool invoked: {}({})", toolName, params);
log.info("{} returning {} items", toolName, results.size());
```

When the AI does something unexpected, logs tell you exactly what happened.

---

## The Technology Stack (And Why)

| Choice | Why |
|--------|-----|
| **Spring Boot 3.5** | Mature, well-documented, great AI support |
| **Spring AI 1.1.2** | Stable release with function calling |
| **H2 Database** | In-memory, zero config, perfect for demos |
| **React 18** | Industry standard, hooks are elegant |
| **TypeScript** | Type safety catches bugs before runtime |
| **Vite** | Fast builds, good HMR |
| **OpenRouter** | Access multiple LLMs with one API key |
| **SSE (not WebSocket)** | Simpler, sufficient for our needs |

---

## How Good Engineers Think

### 1. Start Simple, Add Complexity When Needed

We started with basic CRUD. Then added AI. Then session history. Then MCP. Then live generation.

Each feature was a response to a real need, not a hypothetical future requirement.

### 2. Validate at the Edges

User input is untrusted. Database integrity matters.

Validation happens in `TimelineService`, not controllers or repositories. Single source of truth.

### 3. Fail Fast, Fail Loud

```java
EM em = emRepository.findById(id)
    .orElseThrow(() -> new IllegalArgumentException("EM not found: " + id));
```

Don't return null and let NPEs bubble up. Throw meaningful exceptions immediately.

### 4. Make It Observable

- Structured logging at key points
- Status endpoints (`/live/status`)
- Clear error messages

When something breaks at 2 AM, you want to know exactly what happened.

### 5. Design for the User's Mental Model

Users say "E1", not "entity with id 1". So we added name-based lookups and documented them as PREFERRED.

The system should adapt to users, not the other way around.

---

## What's Next?

This project demonstrates several cutting-edge patterns:
1. **AI tool calling** - LLMs as database clients
2. **MCP integration** - Standardized AI tool exposure
3. **SSE streaming** - Real-time updates without polling
4. **Session-based AI** - Conversations with context

Future directions:
- Persistent database (PostgreSQL)
- Distributed sessions (Redis)
- More sophisticated visualizations
- Authentication and authorization
- Multi-tenant support

---

## File Map (Where to Find Things)

```
t.timeline/
├── src/main/java/com/kk/timeline/
│   ├── ai/
│   │   ├── TimelineAIService.java    # Chat with session history
│   │   ├── ConfigCapture.java        # Hands config tool results to the UI
│   │   ├── TimelineTools.java        # 30 AI tools
│   │   └── TimelineConfigTools.java  # 7 config tools
│   ├── live/
│   │   ├── LiveTimelineGenerator.java # Real-time generation
│   │   └── LiveEvent.java            # Event model
│   ├── mcp/
│   │   ├── McpServerConfiguration.java # Tool registration (ToolCallbackProvider)
│   │   ├── TimelineMcpResources.java  # 4 resources + 8 templates
│   │   └── TimelineMcpPrompts.java   # 8 MCP prompts
│   ├── config/
│   │   └── ChatClientConfiguration.java # OpenRouter headers
│   └── service/
│       └── TimelineService.java      # Business logic + validation
│
├── frontend/src/
│   ├── App.tsx                       # Main component
│   ├── hooks/useLiveFeed.ts         # SSE subscription
│   └── components/
│       ├── TimetableLedger.tsx      # Timetable for the selected EM
│       ├── ChatPanel.tsx            # AI chat interface
│       └── LiveControlPanel.tsx     # Generation controls
│
├── docs/
│   ├── LIVE_TIMELINE_GENERATION.md  # Live generation docs
│   ├── MCP_INTEGRATION.md           # MCP server docs
│   └── FOR[kerem].md               # This file!
│
└── application-*.yml                # Configuration per provider
```

---

## Final Thoughts

Building this project taught me that **AI integration is more about plumbing than magic**. The hard parts aren't the LLM calls - they're:

- Defining clear tool interfaces
- Managing conversation state
- Handling timeouts and errors gracefully
- Making the AI's capabilities match user expectations

The LLM is just a really smart function router. Your job is to give it good functions to route to.

---

*Written with love, caffeine, and occasional frustration.*
*Last updated: 2026-12-04*
