# Build and Configuration

## Tooling

- **Vite 5** for dev server and build pipeline.
- **TypeScript 5** for type safety.
- **React 18** for UI rendering.

Relevant files:

- `frontend/vite.config.ts`
- `frontend/tsconfig.json`
- `frontend/tsconfig.node.json`
- `frontend/package.json`

## Scripts

From `frontend/package.json`:

- `npm run dev`: start Vite dev server.
- `npm run build`: typecheck + build.
- `npm run preview`: preview the built output.
- `npm run lint`: run ESLint (note: no eslint config file is present in repo).

## Deployment Notes

- Production build outputs to `frontend/dist/`.
- API calls are relative (`/api/...`) and assume the backend is reachable at the same host.
- If hosting frontend separately, set up a proxy or rewrite rules to the backend.
