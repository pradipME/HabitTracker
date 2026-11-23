# HabitFlow

Build better habits. One day at a time.

HabitFlow is a complete, locally runnable full-stack habit tracker and portfolio project. It includes a polished React SPA, a Spring Boot REST API, MySQL 8 persistence, real in-app notifications, server-side reminders, analytics, goals, achievements, and profile avatars.

## Repository layout

- [`habitflow/frontend`](habitflow/frontend) — React 19 + Vite + TypeScript SPA (Tailwind CSS v4, TanStack Query, Recharts).
- [`habitflow/backend`](habitflow/backend) — Spring Boot 3.5 / Java 21 REST API with Spring Security, JPA, and MySQL 8.
- [`habitflow/scripts`](habitflow/scripts) — repeatable MySQL 8 verification script.
- [`habitflow/screenshots`](habitflow/screenshots) — captures from the running application.
- [`habitflow/.env.example`](habitflow/.env.example) — complete backend environment variable template.
- [`habitflow/README.md`](habitflow/README.md) — full documentation: features, architecture, setup, environment variables, API reference, testing, and limitations.

## Features

Authentication and profiles; habits and custom categories; scheduling and daily tracking; streaks and calendar; analytics and charts; goals and targets; achievements and XP; database-backed in-app notifications and server-side reminders; settings, themes, and avatars. No mock data and no push/email provider are used.

## Technology stack

React 19, TypeScript, Vite 8, Tailwind CSS v4, TanStack Query 5, React Router 7, Recharts 3, Java 21, Spring Boot 3.5, Spring Security, Spring Data JPA, MySQL 8, JUnit 5, Maven, and npm.

## Architecture

The browser SPA calls the Spring Boot API through the Vite dev-server `/api` proxy. Controllers delegate to user-scoped services and JPA repositories backed by MySQL. JWT authentication, an in-memory auth rate limiter, database leases for scheduled jobs, and a delivery dedupe ledger are enforced server-side. Query caches are invalidated as a family after habit mutations so every derived view stays consistent.

## Prerequisites

JDK 21, Maven 3.9+, Node.js 20+, npm, and MySQL 8 (local Docker is fine).

## Quick start

```bash
cd habitflow
copy .env.example .env        # PowerShell; use cp on macOS/Linux
# Use .env as a template; export DATABASE_URL, DB_USERNAME, DB_PASSWORD, JWT_SECRET in your shell.

cd backend
mvn -q spring-boot:run
```

In another terminal:

```bash
cd habitflow/frontend
npm install
npm run dev
```

Open `http://localhost:5173`, register a local account, and sign in. The backend listens on `http://localhost:8080`.

## Testing

```bash
cd habitflow/backend && mvn -q clean test
cd ../frontend && npm run typecheck && npm run build
node scripts/verify-routes.mjs && node scripts/verify-css.mjs
```

See [`habitflow/README.md`](habitflow/README.md#testing-and-verification) for real MySQL 8 verification commands and full details.

## Production note

The `prod` profile requires explicit database, JWT, CORS, and avatar-storage settings and defaults to `DB_DDL_AUTO=validate`; it never mutates the schema implicitly. No deployment or hosting configuration is included.

## Known limitations

In-app notifications only (no push/email); memory-only access token (refresh signs out); per-instance in-memory rate limiting; no bundled schema migration tool. See the full README for details.
