# Styling and Visual System

The full design system (tokens, components, rules) is in [DESIGN.md](../../DESIGN.md). This page lists where the styles live.

## Tokens

`frontend/src/index.css` defines the tokens as CSS custom properties:

- Grounds: `--bg` (night navy `#0f1626`), `--bg-raised`, `--bg-sunken`, row tints `--bg-row-live`, `--bg-row-selected`, `--bg-hover`.
- Lines: `--line`, `--line-strong`.
- Ink: `--ink` (cream `#efe6d2`), `--ink-2`, `--ink-3`.
- Service colors: `--done`, `--done-cm` (completed), `--platform` (SM start tick, hover), `--signal` (yellow: running service, the live pill and the primary live control only), `--stop` (red: the now-line, and error text).
- Focus rings, selection, caret, links and highlights use cream (`--ink`), never yellow, so they stay visible against running bars.
- Type: `--font-ui` (Barlow Semi Condensed), `--font-data` (Martian Mono, for every time and number). Font sizes are in rem, so text follows the user's font-size setting; text inside the timeline SVG stays in px because the graph geometry is in px.
- `--ink-wash`: cream tint for the ledger arrival flash.

It also defines the `@font-face` rules (fonts are self-hosted in `frontend/src/assets/fonts/`), selection, focus, scrollbar and caret theming, shared button classes (`.btn`, `.btn-primary`, `.btn-icon`, `.btn-quiet`; text controls use `min-height`). Every `:hover` rule in the app sits under `@media (hover: hover)`, so a tapped control does not stay lit on touch screens and a `prefers-reduced-motion` rule.

## Layout

`frontend/src/App.css`:

Breakpoints are in em and the side columns in rem, so a larger browser font moves the layout to the narrower arrangement. The px values apply at the 16px default.

- ≥1180px: top bar above a grid of timeline | ledger (320px), with the assistant (360px) on the right when open.
- 1180–1360px: ledger 310px, assistant 320px.
- 820–1180px: the ledger moves below the timeline (36% of the height).
- <820px: one column; the page scrolls (bar, timeline, ledger, assistant). The top bar takes two lines; the legend and the "outside this window" count hide. The timeline stays a bounded scroller (60vh), so the ledger and assistant are reachable without scrolling past every row.

## Component styles

Each component has its own CSS file next to it: `ConfigurableTimeline.css`, `TimetableLedger.css`, `ChatPanel.css`, `LiveControlPanel.css`, `ModelSelector.css`, `SpeechSettings.css`, `MicrophoneButton.css`, `Clock.css`.

Icons come from `lucide-react`.
