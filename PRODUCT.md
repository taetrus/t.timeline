# Product

<!-- impeccable:product-schema 1 -->

## Platform

web

## Users

The primary user is an **operator** who monitors live timelines for long sessions. They watch EMs, SMs and CMs appear and progress in real time. They ask questions and give commands in natural language, by typing or by voice ("What SM was active for EM3 at 10:30?", "Show only EM2", "Create a CM for SM5"). Scanability during long watches comes first.

## Product Purpose

Timeline Viewer tracks hierarchical, time-bound intervals and shows them on one timeline:

- **EM**: a top-level tracked object (for example a production run, a build pipeline, a patient visit), 15–45 minutes long.
- **SM**: non-overlapping, contiguous intervals inside an EM, `[start, end)`, typically 5–12 minutes.
- **CM**: nested intervals inside an SM. A CM starts at or after its SM start and may extend past the SM end. At most one CM per SM is active at a time.

Success: the operator can see what is active now, what happened when, and get a correct answer or change from the AI without leaving the timeline.

## Positioning

An LLM with 37 declarative tools reads and changes the same data the timeline draws. The AI can also change the view itself (filter, zoom, highlight, time range) through display-config tools. The same tools are exposed to external clients over MCP.

## Operating Context

- Long monitoring sessions with the live feed running (SSE stream, speed multiplier 1×–100×).
- Chat with per-session history (20 messages, 30-minute TTL), voice input through a Whisper server, and model selection (OpenRouter or LMStudio).
- Times are seconds-precision UTC, shown as `HH:MM:SS`.

## Capabilities and Constraints

- Live feed: start, stop, reset, speed; events EM/SM/CM created/updated.
- AI chat: queries, create/update/delete, display config applied to the timeline; "Reset view" restores the default.
- Speech: record, transcribe, optional auto-send, language selection.
- Model selector with free/tool-support filters.
- Users refer to items by **name** (EM1, SM3, CM7), not by database ID. The UI must show names as the primary label.
- A CM that extends past its SM end is valid data and must read as valid, not as an error.
- **Theme must stay dark** (user constraint, 2026-12-04).
- Frontend stack: React 18 + TypeScript + Vite, plain CSS. New dependencies are allowed.

## Evidence on Hand

Only synthetic data from the live-feed generator and the optional sample-data initializer. No real customer data, screenshots, or testimonials exist; do not invent them.

## Product Principles

1. The timeline is the product; everything else serves reading it.
2. "What is active now" must be answerable at a glance.
3. The AI acts on the same view the operator sees; its changes to the view must be visible and reversible.
4. Names, times and durations are exact; never round away seconds.
