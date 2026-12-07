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

## Open the Dev Server from Another Device (Tailscale)

1. Start Vite on all interfaces: `npm run dev -- --host`. Without `--host`, Vite listens only on localhost.
2. Open `http://<tailscale-ip>:3000` or `http://<machine>.<tailnet>.ts.net:3000`.

Vite accepts IP addresses by default but blocks unknown host names with HTTP 403 "Blocked request". `server.allowedHosts` in `vite.config.ts` allows every Tailscale MagicDNS name (`.ts.net`) and every GitHub Codespaces forwarded-port name (`.app.github.dev`). The `/api` proxy forwards to `localhost:8080`, so only port 3000 must be reachable.

## Deployment Notes

- Production build outputs to `frontend/dist/`.
- API calls are relative (`/api/...`) and assume the backend is reachable at the same host.
- If hosting frontend separately, set up a proxy or rewrite rules to the backend.
