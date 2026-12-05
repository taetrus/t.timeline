---
name: Timeline Viewer
description: A live service graph and printed timetable for EM, SM and CM intervals, on a night navy sheet.
colors:
  bg: "#0f1626"
  bg-raised: "#141e33"
  bg-sunken: "#0c1220"
  bg-row-live: "#121c30"
  bg-row-selected: "#182440"
  bg-hover: "#1b2742"
  line: "#1c2840"
  line-strong: "#2c3a57"
  ink: "#efe6d2"
  ink-2: "#9aa6bd"
  ink-3: "#6c7893"
  ink-wash: "rgba(239, 230, 210, 0.16)"
  done: "#253252"
  done-cm: "#3a4a6e"
  platform: "#6fa8dc"
  signal: "#f2c230"
  signal-hover: "#ffd451"
  signal-ink: "#0f1626"
  stop: "#e5533d"
typography:
  display:
    fontFamily: "Barlow Semi Condensed, Arial Narrow, sans-serif"
    fontSize: "30px"
    fontWeight: 700
    lineHeight: 1
    letterSpacing: "0.02em"
  headline:
    fontFamily: "Barlow Semi Condensed, Arial Narrow, sans-serif"
    fontSize: "22px"
    fontWeight: 700
    lineHeight: 1.4
  title:
    fontFamily: "Barlow Semi Condensed, Arial Narrow, sans-serif"
    fontSize: "18px"
    fontWeight: 700
    lineHeight: 1.4
  body:
    fontFamily: "Barlow Semi Condensed, Arial Narrow, sans-serif"
    fontSize: "15px"
    fontWeight: 400
    lineHeight: 1.4
  control:
    fontFamily: "Barlow Semi Condensed, Arial Narrow, sans-serif"
    fontSize: "14px"
    fontWeight: 500
    letterSpacing: "0.02em"
  label:
    fontFamily: "Barlow Semi Condensed, Arial Narrow, sans-serif"
    fontSize: "12px"
    fontWeight: 600
    letterSpacing: "0.06em"
  data:
    fontFamily: "Martian Mono, ui-monospace, monospace"
    fontSize: "11px"
    fontWeight: 400
    fontFeature: "tnum"
  data-clock:
    fontFamily: "Martian Mono, ui-monospace, monospace"
    fontSize: "16px"
    fontWeight: 500
    lineHeight: 1.1
    fontFeature: "tnum"
rounded:
  sheet: "3px"
  key: "2px"
  bubble: "8px"
spacing:
  xs: "4px"
  sm: "6px"
  md: "8px"
  lg: "12px"
  xl: "16px"
  gutter: "20px"
components:
  button:
    backgroundColor: "transparent"
    textColor: "{colors.ink}"
    typography: "{typography.control}"
    rounded: "{rounded.sheet}"
    padding: "0 12px"
    height: "32px"
  button-hover:
    backgroundColor: "{colors.bg-hover}"
  button-signal:
    backgroundColor: "{colors.signal}"
    textColor: "{colors.signal-ink}"
    rounded: "{rounded.sheet}"
    padding: "0 12px"
    height: "32px"
  button-signal-hover:
    backgroundColor: "{colors.signal-hover}"
  button-signal-disabled:
    backgroundColor: "{colors.done}"
    textColor: "{colors.ink-3}"
  button-icon:
    textColor: "{colors.ink}"
    rounded: "{rounded.sheet}"
    size: "32px"
  live-pill:
    backgroundColor: "transparent"
    textColor: "{colors.ink-2}"
    rounded: "{rounded.sheet}"
    padding: "0 10px"
    height: "26px"
  live-pill-running:
    backgroundColor: "{colors.signal}"
    textColor: "{colors.signal-ink}"
  window-switch:
    backgroundColor: "transparent"
    textColor: "{colors.ink-2}"
    typography: "{typography.data}"
    height: "26px"
  window-switch-active:
    backgroundColor: "{colors.ink}"
    textColor: "{colors.signal-ink}"
  ledger-status-running:
    backgroundColor: "{colors.signal}"
    textColor: "{colors.signal-ink}"
    rounded: "{rounded.sheet}"
    padding: "2px 8px"
  chat-input:
    backgroundColor: "{colors.bg}"
    textColor: "{colors.ink}"
    rounded: "{rounded.sheet}"
    padding: "10px 12px"
  tooltip:
    backgroundColor: "{colors.bg-raised}"
    textColor: "{colors.ink}"
    rounded: "{rounded.sheet}"
    padding: "8px 10px"
---

# Design System: Timeline Viewer

## Overview

**Creative North Star: "The Railway Timetable"**

Each EM is a service on a railway timetable. The timeline is the service graph. The selected EM reads as a printed timetable sheet with stop, arrival, departure and duration columns. The ground is a night navy sheet. Type is cream. Colour carries state, not decoration: yellow means a service runs now, red marks the present moment and errors.

The system is dense and flat. An operator watches it for long sessions, so a 1440x900 screen shows about 14 services at once. Rules and hairlines divide the space; there are no cards and no shadows on the sheet. Names (EM1, SM3, CM7) are the primary labels everywhere. Every time and number is set in a tabular mono, so columns of digits align and seconds never shift.

The system rejects the grey dashboard card grid and the rainbow Gantt chart.

**Key Characteristics:**
- Night navy ground, cream ink, one signal colour for running service.
- Condensed sans for names, tabular mono for every time and number.
- Phase reads from fill and stroke: solid, solid-then-outline, dashed outline.
- Hairline rules and square-ish corners (3px); flat surfaces.
- Dense rows (about 51px per EM).

## Colors

A dark, desaturated navy sheet with cream ink and two signal colours that carry meaning only.

### Primary
- **Signal Yellow** (signal): Running service only. Running SM bars and CM lines, running SM labels, the running phase meta under an EM name, running ledger rows, the RUNNING status tag, the LIVE pill while the feed runs, the primary live control (Start), and the 2px rule under the top bar.
- **Signal Yellow Lit** (signal-hover): Hover state of the primary live control.
- **Signal Ink** (signal-ink): Text on any yellow or cream fill. It equals the ground colour.

### Secondary
- **Signal Red** (stop): The now-line and its time flag on the axis, and errors (offline warning, error text, error dot).

### Tertiary
- **Platform Blue** (platform): The 2px start tick on the left edge of each SM bar (the "platform edge"). Also the hover colour of EM names and of item names in chat replies.

### Neutral
- **Night Navy** (bg): The sheet. Page ground, axis band, input fields.
- **Raised Navy** (bg-raised): The timetable ledger panel, tooltips and popovers.
- **Sunken Navy** (bg-sunken): The assistant column.
- **Live Row Band** (bg-row-live): Row band behind a running EM.
- **Selected Row Band** (bg-row-selected): Row band behind the selected EM or ledger row.
- **Hover Navy** (bg-hover): Hover fill of controls and ledger rows; user chat bubble.
- **Grid Hairline** (line): Time grid, ledger row rules, ledger column rules.
- **Panel Edge** (line-strong): Panel borders, control borders, axis bottom rule, scrollbar thumb.
- **Cream** (ink): Primary text, EM names, focus rings, selection, caret, links, AI highlights, active segment fills.
- **Slate Ink** (ink-2): Secondary text, labels, column heads, scheduled outlines, placeholders.
- **Faint Ink** (ink-3): Disabled text and decoration only. Never body text.
- **Cream Wash** (ink-wash, `rgba(239, 230, 210, 0.16)`): The one-time flash on a ledger row that has just arrived.
- **Completed Slate** (done): Fill of a completed SM. Also the disabled fill of the signal button.
- **Completed CM Slate** (done-cm): Fill of a completed CM line and its overrun dash.

### Named Rules
**The One Signal Rule.** Signal yellow means "running now". It appears only on running service, the LIVE pill, the primary live control and the 2px rule under the top bar. Nothing else is yellow.

**The Red Is Now Rule.** Red marks the now-line and errors. Nothing else is red.

**The Cream Focus Rule.** Focus rings, text selection, the caret, links, chat name links, checkbox accent and AI highlights are cream, never yellow. A yellow ring would vanish against a running bar. The frontend treats the backend default highlight (#ffcc00) and the backend `DisplayConfig.defaults()` colours as "not set" and keeps the timetable palette.

## Typography

**Display Font:** Barlow Semi Condensed 400, 500, 600, 700 (with Arial Narrow, sans-serif)
**Data Font:** Martian Mono, variable 400–500 (with ui-monospace, monospace)

**Character:** A condensed signage sans for names and headings, like a station board. A wide engineering mono for every time and number, always with tabular figures. Both fonts are self-hosted WOFF2 files with their OFL licences beside them.

### Hierarchy
- **Display** (700, 30px, line-height 1, 0.02em, uppercase): The selected EM name at the top of the ledger. The wordmark uses the same voice at 21px, 0.05em, uppercase. Empty and error states use 28px.
- **Headline** (700, 22px): Ledger detail heading, empty-graph title. The assistant title uses 20px.
- **Title** (700, 18px): EM names in the service graph; assistant welcome heading.
- **Body** (400, 15px, line-height 1.4): Default text. Chat messages use line-height 1.5 and a 62ch maximum width. State text holds to 46–52ch.
- **Control** (500, 14px, 0.02em): Buttons. The signal button uses 600.
- **Label** (600, 12px, 0.06em, uppercase): Ledger column heads, the provider label, the status tag (13px). Sheet labels such as Departed and Elapsed are 12px, 0.04em, sentence case, in slate ink.
- **Data** (Martian Mono 400, 11px, tabular): Axis ticks, phase meta under EM names, ledger times, the window switch. Header values and speed use 12–13px. The clock uses 16px at 500.

Sizes are given in px at the 16px browser default. HTML text is set in rem, so it follows the user's font-size setting. Text inside the service graph SVG stays in px, because the graph geometry (row height, label fit) is set in px.

### Named Rules
**The Mono Number Rule.** Every time, duration, count and speed is set in Martian Mono with tabular figures. Names and prose are never mono.

**The Exact Seconds Rule.** Times read `HH:MM:SS`. Durations keep their seconds. Nothing rounds seconds away.

## Layout

The app is one full-height screen. A top bar of at least 56px sits above a work area. The work area holds the service graph (flexible width) beside the ledger (320px). The assistant column (360px) sits to the right and can collapse.

- **Top bar:** wordmark, live controls (LIVE pill, Start or Stop, Reset, speed), a spacer, the view chip when the assistant has changed the view, the model name, the clock. A 2px signal rule closes the bar. Padding 8px 20px.
- **Service graph:** a guide strip (window switch, time span, totals, legend), then a sticky time axis (34px), then EM rows. The label column is 132px. Running EMs sort first while the view follows now.
- **Row density:** EM rows are about 51px at the defaults. Each row holds an 18px SM bar and two alternating 4px CM lanes below it. The EM name (18px) and its phase meta (11px mono) stack in the label column.
- **Spacing rhythm:** 6px and 8px inside controls, 12–16px between groups, 20px gutters on the bar, guide and ledger.

Breakpoints are set in em and the side columns in rem, so a larger browser font size moves the layout to the narrower arrangement. The px values below apply at the 16px default.

Breakpoints:
- **1360px:** the ledger narrows to 310px and the assistant to 320px. The ledger keeps the width its four columns need.
- **1280px:** the model name leaves the top bar.
- **1180px:** the ledger moves under the graph and takes 36% of the height.
- **820px:** one scrolling column: bar, work, assistant. The graph takes 60vh and the assistant 80vh. Live controls drop to a second bar line. The legend and the "outside this window" count hide.

## Elevation & Depth

The sheet is flat. Depth comes from three tonal levels of navy: sunken (assistant), ground (graph), raised (ledger). Panel edges are 1px rules. One soft shadow exists, and only for things that float above the sheet.

### Shadow Vocabulary
- **Pop** (`box-shadow: 0 8px 24px rgba(3, 6, 14, 0.55)`): The graph tooltip and the speech settings popover. Nothing else.

### Named Rules
**The Flat Sheet Rule.** Panels, rows and controls carry no shadow. Use tone and 1px rules to separate surfaces.

## Shapes

Corners are nearly square: 3px on controls, tags, inputs, tooltips and popovers. Keyboard keys use 2px. The user chat bubble is the one soft shape (8px, with a 2px tail corner). Typing dots and the error dot are circles.

Lines carry most of the form. SM bars are flat rectangles with a 2px platform tick on the left edge. CMs are 4px lines. Ledger rows have 1px hairline rules below and between columns. The ledger head closes with a 2px cream rule.

### Named Rules
**The Phase Stroke Rule.** Phase reads from fill and stroke, not from new colours. Completed is a solid slate fill. Running is solid yellow up to now, then a 1.5px yellow outline to the planned end. Scheduled is a dashed slate-ink outline (1.5px, 3/2 dash).

**The Valid Overrun Rule.** A CM that runs past its SM end continues as a dashed line (4/3 dash) in its phase colour. It is valid data. Never style it as an error.

## Components

### Buttons
Quiet, ruled controls; one yellow button for the live action.
- **Shape:** 32px high, 3px corners, 1px panel-edge border, 0 12px padding, 16px Lucide icon with 6px gap.
- **Default:** transparent fill, cream text. Hover (only on devices that can hover, for every control in the app, so a tapped control does not stay lit): hover-navy fill, faint-ink border. Pressed: hover-navy fill. Disabled: faint-ink text. Text controls use a minimum height, so they grow with the text.
- **Signal:** yellow fill and border, signal-ink text, 600 weight. Hover: lit yellow. Disabled: completed-slate fill, faint-ink text. Reserved for the primary live control (Start).
- **Quiet:** no border until hover. Used for Reset, Clear, Reset view, collapse.
- **Icon:** 32px square, used for collapse, refresh, mic and settings. The mic while recording is inverted cream (cream fill, signal-ink icon); recording is not an error, so it is never red.
- **Focus:** 2px cream outline, 2px offset, on every control.

### Chips and tags
- **LIVE pill:** 26px, 13px uppercase 700 at 0.08em, with the speed in mono. Off: slate ink in a panel-edge border. Running: yellow fill, signal-ink text.
- **Status tag:** RUNNING is yellow fill. SCHEDULED is a dashed slate-ink border. Completed is a plain panel-edge border.
- **View chip:** a faint-ink bordered chip in the top bar that names the assistant's view change and resets it in one click.
- **Example prompts:** ruled 3px buttons stacked in the assistant welcome.

### Segmented control (time window)
1m / 5m / 15m / 1h / All in a ruled strip. 26px high, 11px mono, 1px dividers. The active window is a cream fill with signal-ink text.

### Inputs / Fields
- **Style:** ground-navy fill, 1px panel-edge border, 3px corners. Selects carry a slate chevron and mono text for model names.
- **Focus:** the chat input shifts its border to slate ink; other fields use the cream focus ring.
- **Range:** a 2px panel-edge track with a 12x16px cream thumb.
- **Checkboxes:** native, with cream accent.

### Service graph (signature)
- EM rows on a shared time axis. Running EMs get the live row band; the selected EM gets the selected band.
- Bars follow the Phase Stroke Rule. SM labels sit on or beside the bar; on a yellow fill they switch to signal ink.
- The now-line is a 2px red vertical with a red time flag on the axis. A cream dashed marker (1.5px, 6/4) marks a time the operator double-clicks; Escape or a click clears it. On touch, a tap pins the tooltip (time and item path), with Set marker, Clear marker and Close; scrolling closes it.
- AI highlights draw a cream 2px outline; other items dim to 30% opacity.
- **Keyboard:** the graph is one Tab stop (roving tabindex). Arrow Left and Right move within a row (EM, then its SMs and CMs). Arrow Up and Down move between rows. Home and End jump to the first and last item. A "Skip to timetable" link sits just before the rows and appears on keyboard focus as a cream tag.

### Timetable ledger (signature)
- A raised panel. The head shows the EM name in display type, the status tag, an EM switch, and Departed / Elapsed / Stops in sheet labels with mono values. A 2px cream rule closes the head.
- Columns: Stop, Arr, Dep, Dur, with hairline column rules and sticky uppercase heads.
- SM rows use 15px 600 stop names. CM rows indent 14px and use slate ink.
- Running row: yellow text, Dep shows "—", Dur shows elapsed/planned with the planned part in slate ink. Scheduled rows use slate ink.
- A detail block below the table shows the selected stop in a two-column grid.

### Assistant
- Sunken column with a 1px left rule. User messages sit right in a hover-navy bubble; assistant messages are plain cream text. Item names in replies are underlined cream buttons that select the item on the graph.
- Errors use red text.

### Motion
- One authored arrival: a new ledger row flashes a 16% cream tint that fades over 1400ms.
- State transitions use 160ms on `cubic-bezier(0.16, 1, 0.3, 1)`. Bar fills ease over 300ms.
- Typing dots (1.2s loop) and a spinner (900ms) show waiting.
- Under `prefers-reduced-motion`, every animation and transition collapses to one 1ms iteration and smooth scroll turns off.

## Do's and Don'ts

### Do:
- **Do** keep yellow for running service, the LIVE pill, the primary live control and the 2px top-bar rule.
- **Do** keep red for the now-line and errors.
- **Do** make focus rings, selection, caret, links and AI highlights cream (2px outline, 2px offset).
- **Do** show phase with the Phase Stroke Rule: solid slate, yellow solid-then-outline, dashed slate-ink outline.
- **Do** draw a CM overrun as a dashed line in its phase colour.
- **Do** set every time and number in Martian Mono with tabular figures, as `HH:MM:SS`.
- **Do** use names (EM1, SM3, CM7) as the primary label of every item.
- **Do** separate surfaces with navy tone steps and 1px rules.
- **Do** keep EM rows dense (about 51px) so about 14 services fit on a 1440x900 screen.
- **Do** keep the graph a single Tab stop with arrow-key navigation.

### Don't:
- **Don't** use yellow for highlights, focus, selection, links, secondary buttons or decoration.
- **Don't** use red for anything except the now-line and errors.
- **Don't** let backend default colours (#ffcc00 highlight, `DisplayConfig.defaults()` colours) override the timetable palette.
- **Don't** put panels in cards or give them shadows; the pop shadow is for floating tooltips and popovers only.
- **Don't** colour services by category (no rainbow Gantt); colour means phase.
- **Don't** style a CM overrun as an error.
- **Don't** use faint ink (ink-3) for readable text.
- **Don't** switch to a light theme.
