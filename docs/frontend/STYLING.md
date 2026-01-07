# Styling and Visual System

## Theme System

Global theme variables live in `frontend/src/index.css` as CSS custom properties:

- Backgrounds: `--bg-primary`, `--bg-secondary`, `--bg-tertiary`.
- Text colors: `--text-primary`, `--text-secondary`, `--text-muted`.
- Accent colors (amber): `--accent-primary`, `--accent-hover`, `--accent-muted`.
- Timeline colors: `--sm-fill`, `--cm-fill`, and related strokes.

The UI uses a dark console-inspired palette with amber highlights.

## Layout Styling

- `frontend/src/App.css` defines the global layout grid and section containers.
- The app uses CSS grid to keep the timeline and chat panel in a stable two-column view.
- Responsive layout stacks on smaller screens.

## Timeline Styles

File: `frontend/src/components/TimelineGraph.css`

Key styles:

- SVG baseline and ticks with muted gray tones.
- SM/CM bars use striped patterns defined in SVG `defs`.
- Tooltip styling matches the dark theme.
- Marker line uses a red accent for contrast.

## Chat Panel Styles

File: `frontend/src/components/ChatPanel.css`

Key styles:

- Compact header with clear, muted subtitle.
- Message bubbles with role-based color differences.
- Typing indicator uses animated dots.
- Example queries are styled as clickable buttons.

## Fonts and Typography

- Global font stack uses system fonts for performance.
- Monospace font is applied to timeline labels and tick marks for technical clarity.
