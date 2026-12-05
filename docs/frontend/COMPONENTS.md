# Component Design

The main screen uses a railway-timetable metaphor: each EM is a service, the timeline is the service graph, and the selected EM reads as a timetable ledger. The visual system is in [DESIGN.md](../../DESIGN.md).

## App

File: `frontend/src/App.tsx`

Responsibilities:

- Owns global UI state: EMs, loading/error flags, chat messages, session ID, live status, timeline config, the current selection, the current model ID and the chat open/closed state.
- Fetches timeline data on mount and after AI responses.
- Connects to SSE via `useLiveFeed` and shows "Live connection lost, reconnecting" in the top bar when the stream drops.
- Routes chat messages to the API client and applies the AI display config to `ConfigurableTimeline`.

Key behaviors:

- **Top bar**: wordmark, live controls, assistant view chip, model ID (hidden below 1280px), clock and an "Assistant" button when the chat is closed.
- **Selection**: one `Selection` (`{ kind: 'em' | 'sm' | 'cm', id }`) is shared by the timeline, the ledger and chat name links.
- **View chip**: when the AI sets a config, the bar shows "View set by assistant: highlight, filter…" with a "Reset view" button.
- **Backend defaults**: every config tool returns `DisplayConfig.defaults()` (`TimelineConfigDTO.java`) and the default highlight `#ffcc00`. `withoutBackendDefaults` (`types.ts`) drops values that only echo those defaults, so the timetable palette and the cream highlight stay unless the AI sets a color on purpose. (Yellow means "running" on this board.)
- **Keyboard**: `/` opens the assistant and focuses its input (ignored while typing in a field).
- **States**: loading, error (with Retry) and empty ("No EMs yet"). The empty state offers "Start live feed" only when the feed is known to be stopped.

## ConfigurableTimeline

File: `frontend/src/components/ConfigurableTimeline.tsx`

Responsibilities:

- Renders one row per EM on a shared time axis, with SM bars and CM lines.
- Merges partial AI config with `DEFAULT_TIMELINE_CONFIG`.
- Supports AI filtering, highlighting, zoom, tooltips, markers and tick display.

Notable features:

- **Phase**: the live generator writes planned end times, so each item has a phase relative to now (`phaseOf` in `timeFormat.ts`):
  - completed: solid bar;
  - running: yellow up to now, then an outline to the planned end;
  - scheduled (starts after now): dashed outline.
- **Time window**: 1m / 5m / 15m / 1h windows follow now; All fits every item. Default: 1m while anything runs, All otherwise. An AI `zoom.timeRange` replaces the switch with "Range set by assistant".
- **Row order**: while a window follows now, running and scheduled EMs come first (newest on top, so the ledger's default EM is the first row), then completed EMs (latest end first).
- **AI focus**: a fresh AI highlight fits the time domain to the highlighted items ("Fitted to highlight") and scrolls to the first one. An AI filter switches to All. Picking a window ends the fit.
- **CM lanes**: CMs alternate between two lanes per SM, so a CM that runs past its SM end (valid) does not collide with the next SM's CM. The overrun part is dashed.
- **Ticks**: tick spacing depends on the time span and the pixel width (labels need about 84px). Labels under the now flag are hidden.
- **Density**: rows are about 51px at the default bar heights (SM 18, CM 4), so 14 services fit at 1440x900.
- **Labels**: each SM label is clipped to its bar and shows only if it fits. A running label is dark on the solid part and yellow over the outline.
- **Keyboard**: the graph is one Tab stop (roving tabindex). Left/Right move along a row (EM, then its SMs and CMs), Up/Down move between rows, Home/End jump in a row. A "Skip to timetable" link appears on keyboard focus.
- **Interaction**: click or Enter/Space on an EM, SM or CM selects it. With a mouse or pen, the tooltip shows the time under the pointer and the hovered path (read from each item's `data-path`). Double-click places a marker; click or Escape clears it.
- **Touch**: a tap selects the item under it and pins the tooltip at the tap. The pinned tooltip offers Set marker, Clear marker and Close; scrolling the graph closes it. The tooltip flips to the left of the pointer near the right edge.
- **Rendering cost**: each EM row is a memoized `EMRow`. A completed row skips the once-a-second clock redraw (`sameRow` ignores `now` while the row stays completed), and hover no longer redraws rows. The time domain object stays the same while its bounds do not change.
- **Row culling**: only rows inside the scroll viewport, plus 10 rows above and below (`OVERSCAN_ROWS`), are drawn. The row that holds the Tab stop and its neighbours always stay drawn, so the Tab stop never disappears and Up/Down always find a row. The SVG keeps its full height, so the scrollbar is unchanged. Rows outside the drawn range are not in the accessibility tree; the ledger's EM switcher and arrow-key navigation still reach every EM.

## TimetableLedger

File: `frontend/src/components/TimetableLedger.tsx`

Responsibilities:

- Shows the EM that owns the selection, or else the most recent running EM, or else the most recent EM.
- Header: EM name, status (Running / Scheduled / Completed), EM switcher, departed time, elapsed or total duration, and SM/CM counts.
- Table: Stop / Arr / Dep / Dur for each SM, with its CMs indented below, separated by hairline column rules. A running stop shows Dep "—" (planned time in the tooltip) and Dur as elapsed/planned, for example `4s/13s`. A CM past its SM end shows "+Xs past SMn".
- Detail block for a selected SM or CM: start, planned or actual end, status, duration, ID, CM count, overrun.
- Rows that arrive after the first render flash once.

## LiveControlPanel

File: `frontend/src/components/LiveControlPanel.tsx`

An inline top-bar group: status pill, Start live feed / Stop, Reset and a 1–50× speed slider. The pill says "Checking…" until the first status arrives and "Offline" while the live stream or the backend is unreachable; the controls are disabled in both cases.

## ChatPanel

File: `frontend/src/components/ChatPanel.tsx`

Responsibilities:

- Header: "Assistant", Clear and a hide button; the model selector below.
- Shows the chat history, example prompts and a typing indicator.
- Turns EM/SM/CM names in assistant replies into links that select the item, when the name exists on the timeline.
- Voice input through `MicrophoneButton` and `SpeechSettings`.
- `Ctrl`/`Cmd`+`Enter` sends; `Escape` leaves the input.
- Autoscroll moves only the message log, not the page.

The component is UI-only; it delegates network work to `App`.

## ModelSelector, SpeechSettings, MicrophoneButton, Clock

- `ModelSelector`: provider label, model dropdown, refresh button, Free / Tool-calling filters. `onStatusChange` reports the current model to `App` for the top bar.
- `SpeechSettings`: language (Türkçe / English) and auto-send toggle.
- `MicrophoneButton`: idle, recording and transcribing states (lucide icons).
- `Clock`: local wall-clock time (HH:MM:SS) and date.

## Hooks and helpers

- `hooks/useLiveFeed.ts`: SSE connection with exponential-backoff reconnect. Returns `connection` (`connecting` | `open` | `lost`) as React state.
- `hooks/useNow.ts`: current time in ms, updated each second.
- `timeFormat.ts`: `formatClock`, `formatDuration`, `formatDelta`, `phaseOf`, `emPhase`. Format helpers return "—" for an invalid time instead of throwing.
