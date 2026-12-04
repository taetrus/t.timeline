# Repository Guidelines

## Project Structure & Module Organization

- Backend lives in `src/main/java/com/kk/timeline/` with layered packages: `controller/`, `service/`, `repository/`, `domain/`, `ai/`, `dto/`, and `config/`.
- Backend configuration is in `src/main/resources/application.yml` with profile overrides in `application-openrouter.yml` and `application-lmstudio.yml`.
- Frontend lives in `frontend/`; React source is in `frontend/src/` and UI components are in `frontend/src/components/`.
- Generated artifacts go to `target/` (backend) and `frontend/dist/` (frontend).

## Build, Test, and Development Commands

- `mvn clean install`: build backend and run tests.
- `mvn spring-boot:run`: run backend on `http://localhost:8080`.
- `mvn test`: run backend tests (Spring Boot test stack).
- `npm install` (in `frontend/`): install frontend dependencies.
- `npm run dev`: start Vite dev server at `http://localhost:3000`.
- `npm run build`: typecheck and build frontend.
- `npm run preview`: preview the built frontend.
- `npm run lint`: run ESLint (frontend).
- `setup-env.bat`, `run-backend.bat`, `run-frontend.bat`: Windows helpers for setup and local runs.

## Coding Style & Naming Conventions

- Java: 4-space indentation, PascalCase class names (e.g., `TimelineService`), camelCase methods, lowercase packages.
- TypeScript/React: 2-space indentation, PascalCase components (e.g., `TimetableLedger`), camelCase hooks and functions.
- Co-locate styles with components (e.g., `ChatPanel.tsx` + `ChatPanel.css`).
- No repository-wide formatter is configured; keep edits consistent with nearby code.

## Testing Guidelines

- Backend tests belong in `src/test/java` and should be named `*Test.java`.
- Run tests with `mvn test`. Add Spring Boot slice tests when possible.
- Frontend has no test runner configured; if you add one, use `*.test.tsx` and document the command here.

## Commit & Pull Request Guidelines

- Recent commits use short, sentence-style messages without prefixes. Follow that pattern.
- PRs should include: a concise summary, linked issue (if any), test commands run, and UI screenshots/GIFs for frontend changes.
- Call out any AI configuration or environment variable changes explicitly.

## Security & Configuration Tips

- Configure AI access via `OPENAI_API_KEY`, `OPENAI_BASE_URL`, and `OPENAI_MODEL` (or a local `.env`).
- Do not commit real API keys or local settings files.
- H2 is in-memory by default; data resets on restart.
