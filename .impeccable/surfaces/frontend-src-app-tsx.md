---
version: 1
slug: "frontend-src-app-tsx"
primary_target: "frontend/src/App.tsx"
related_targets: ["frontend/src/components/ConfigurableTimeline.tsx","frontend/src/components/ChatPanel.tsx"]
---

# Surface: Timeline Viewer main screen

Mode: Operate. Single-screen app: live timeline, selection ledger, AI chat.
Audience: an operator watching live EM/SM/CM intervals for long sessions; asks and commands by chat or voice.
Task: see what is running now, read exact times and durations, ask the AI, see the AI's view changes and undo them.
Constraints: dark theme (user); names (EM1, SM3, CM7) are the primary labels; a CM past its SM end is valid; all existing behavior stays (live feed controls, AI display config, speech, model selection, session chat).
Chosen from the decision page on 2026-12-04 after five hands; user asked for "station timetable" and similar, then picked Railway Timetable.

## Direction contract

THESIS: Each EM is a service on a railway timetable. The timeline is the service graph; the selected EM reads as a printed timetable ledger with stop, arrival, departure and duration columns. It refuses the generic grey dashboard card grid and the rainbow Gantt.

OWN-WORLD: Night navy ground (#0f1626 family) with a raised ledger panel; cream type (#efe6d2); muted slate for completed service; signal yellow (#f2c230) only for running service and the primary live control; signal red only for the now-line. Condensed sans (Barlow Semi Condensed) for names and headings, a mono (Martian Mono) for every time and number, tabular. A 2px yellow rule under the top bar, hairline rules in the ledger, SM bars with a left "platform" edge, CMs as thin lines below; overruns as dashed.

STORY: The operator sees which services run now (yellow), how long each SM has run, and the exact times of any stop. Clicking any bar or ledger row selects it; the AI's filter/zoom/highlight shows as a visible "view changed" chip that resets in one click. Names in AI replies select their item on the timeline.

FIRST VIEWPORT: Top bar 56px: wordmark, LIVE pill with speed, Start/Stop, Reset, speed, assistant view chip, model, local-time clock (HH:MM:SS, the operator's wall clock). Left ~60%: window switch (1m/5m/15m/1h/All; follows now while live), EM totals, time axis plus EM rows (name, phase, SM bars, CM lines, red now-line); running EMs first while following. Bars show phase: completed solid, running solid to now then outline to the planned end, scheduled dashed outline. Middle ~25%: timetable ledger for the selected EM (default: most recent running EM). Right 360px: chat panel, collapsible. Primary action: the live start/stop control in the top bar.

FORM: Railway Timetable; position 1 on my grounded list (shown as the pick card in hand 1, re-requested by the user in hand 5); seed:e2b0b525299d966b.

FINISH: unreviewed and undocumented is unfinished; this build ends with the finish review, the verdict, DESIGN.md, and every shipping raster carrying its provenance
