# app

React + TypeScript frontend (Vite + Vitest + Playwright) for Open Bank.
Strict TypeScript, no `any`; TanStack Query for all API access; every data
screen implements loading/empty/error states.

## Purpose

The Open Bank web application — a banking frontend providing account
management, transfers, transaction history, and authentication flows.

## Commands

```bash
pnpm install && pnpm dev
pnpm typecheck && pnpm lint && pnpm test
pnpm test:e2e   # Playwright
pnpm build      # → dist/
```

## Conventions

- Strict TypeScript, no `any`
- TanStack Query for all API access
- Every data screen implements loading/empty/error states

## Validation

`tsc --noEmit` + ESLint + Vitest clean; coverage ≥80% for new/changed code.

See the root [`AGENTS.md`](../../../AGENTS.md) and
[`docs/agent-rules/rules.md`](../../../docs/agent-rules/rules.md).

## Desktop (Tauri)

The same frontend ships as a desktop app via the Tauri shell in `src-tauri/`:

```bash
pnpm tauri:dev     # webview shell against the vite dev server
pnpm tauri:build   # production bundle, frontend from dist/
```

The shell is a thin wrapper — all behaviour lives in the React app. API access
uses the same resolution as the browser build: `/api` same-origin by default,
or `VITE_API_BASE` to point at a remote gateway. Inside the desktop shell
there is no same-origin backend, so run the stack with `docker compose up` and
set `VITE_API_BASE=http://localhost:8080` when building for desktop.

## Docker

The `Dockerfile` in this directory builds the static SPA and serves it with
nginx — it is the frontend service in the root `docker-compose.yaml`.
