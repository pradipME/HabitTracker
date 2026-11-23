# HabitFlow

Build better habits. One day at a time.

HabitFlow is a locally runnable, full-stack habit tracker: a polished React SPA backed by a Spring Boot REST API and MySQL 8. It covers authentication, habit scheduling, daily tracking, streaks, calendar history, analytics, goals, achievements/XP, a database-backed notification inbox, server-side reminders, settings, and profile avatars.

This repository contains the active implementation only. The obsolete nested Phase-1 scaffolds were removed during the Phase 14 audit.

## Features

- **Authentication & profile** — registration, login, stateless JWT bearer auth, logout, change password, profile edits, avatar upload/download/delete, and per-user preferences.
- **Habits & categories** — create/edit/archive/restore/delete habits, daily/weekly/custom-day schedules, date ranges, icons and colours, plus built-in and custom categories with reassignment on delete.
- **Daily tracking** — complete or undo habits for today or a past date, with a date picker, progress ring, and scheduled-habit filtering.
- **Streaks & calendar** — current/longest streaks, completion heatmap, month navigation, and per-habit history.
- **Analytics** — real completion trends, weekday patterns, habit consistency, and summary cards derived from stored logs.
- **Goals & targets** — time-bound goals linked to habits, progress refresh on completion, status filters, and a goal summary.
- **Achievements & XP** — unlock rules evaluated from real activity, level/XP progression, recent unlocks, and a privacy-safe leaderboard.
- **Notifications & reminders** — in-app inbox with unread counts, read/delete actions, server-side reminder CRUD and toggles, and scheduled delivery with dedupe keys.
- **Settings & preferences** — appearance theme, notification preferences, timezone, and optional local browser alerts (explicitly opt-in).

No push provider or email delivery is configured. `emailNotifications` is a reserved preference with no delivery backend.

## Technology stack

| Layer | Technology |
|---|---|
| Frontend | React 19, TypeScript 7, Vite 8, Tailwind CSS v4, TanStack Query 5, React Router 7, Recharts 3, lucide-react |
| Backend | Java 21, Spring Boot 3.5, Spring MVC, Spring Security, Spring Data JPA / Hibernate 6, Bean Validation |
| Auth | BCrypt password hashes, HMAC-SHA256 JWT access tokens, token-version invalidation on password change |
| Database | MySQL 8 (`utf8mb4`); H2 in MySQL mode for isolated tests |
| Build/test | Maven, npm, JUnit 5, Spring Boot Test, Mockito, Vite build, custom route/CSS verification scripts |

## Architecture overview

```
Browser (React SPA)
  └── Vite dev server proxies /api → http://localhost:8080
        └── Spring Boot REST API (:8080)
              ├── JWT filter + in-memory auth rate limiter
              ├── Controllers → services → JPA repositories
              ├── MySQL 8 (all user data, notification inbox, delivery ledger, scheduler leases)
              └── Scheduled jobs (reminders, deadlines, streaks, summaries, retention cleanup)
```

- Every `/api/v1/**` resource is user-scoped from the JWT principal; clients never send another user id.
- The SPA stores the access token in memory only. A full page refresh therefore signs the user out; this is intentional.
- Mutations use a shared invalidation helper so habits, tracking, streaks, analytics, goals, achievements, gamification, notifications, and reminders stay consistent.
- Scheduled jobs use a database lease table and a dedupe ledger so multi-instance runs do not duplicate deliveries.
- Production defaults to schema validation; schema creation/evolution is an external reviewed process (no Flyway/Liquibase baseline is bundled).

## Prerequisites

- JDK 21 (the Maven build targets Java 21).
- Maven 3.9+.
- Node.js 20+ and npm.
- MySQL 8.0+ (local Docker is fine), or the Docker CLI to run a throwaway local container.
- PowerShell for `scripts/verify-mysql.ps1`, or adapt the environment variables in a POSIX shell.

## Local installation

From the repository root:

```bash
cd habitflow
copy .env.example .env          # PowerShell
# cp .env.example .env          # macOS/Linux
```

`.env.example` is a checklist/template; Spring Boot reads process environment variables and does not auto-load `.env`. Export the values in your shell using the commands in the startup sections below. At minimum you need `DATABASE_URL`, `DB_USERNAME`, `DB_PASSWORD`, and `JWT_SECRET`. Generate a secret with:

```bash
openssl rand -base64 48
```

Install frontend dependencies:

```bash
cd frontend
npm install
```

## Environment variables

Copy `habitflow/.env.example` as the complete template. Never commit the filled `.env`, credentials, or keys.

| Variable | Required | Default | Purpose |
|---|---|---|---|
| `DATABASE_URL` | Yes | local MySQL URL | JDBC connection string. Use TLS in production. |
| `DB_USERNAME` | Yes | `root` | Database user. |
| `DB_PASSWORD` | Yes | empty | Database password. |
| `JWT_SECRET` | Yes | none | Raw text ≥32 bytes or Base64 of ≥256 bits. |
| `JWT_EXPIRATION_MS` | No | `900000` | Access-token lifetime in milliseconds. |
| `SPRING_PROFILES_ACTIVE` | No | `dev` | `dev` for local work; `prod` enables strict checks. |
| `DB_DDL_AUTO` | No | `update` (dev) / `validate` (prod) | Hibernate schema mode. Production never mutates schema by default. |
| `APP_CORS_ALLOWED_ORIGINS` | No | localhost dev ports | Comma-separated browser origins. Credentials are not allowed. |
| `RATE_LIMITING_ENABLED` | No | `true` | Enables the in-memory auth endpoint limiter. |
| `RATE_LIMIT_LOGIN_CAPACITY` / `_REFILL_MINUTES` | No | `10` / `15` | Login bucket. |
| `RATE_LIMIT_REGISTER_CAPACITY` / `_REFILL_MINUTES` | No | `5` / `60` | Registration bucket. |
| `RATE_LIMIT_PASSWORD_CAPACITY` / `_REFILL_MINUTES` | No | `10` / `15` | Password-change bucket. |
| `AVATAR_STORAGE_DIR` | No | `./uploads/avatars` | Persistent upload directory. Required in `prod`. |
| `AVATAR_MAX_SIZE_BYTES` | No | `2097152` | Maximum avatar file size. |
| `AVATAR_MAX_REQUEST_SIZE_BYTES` | No | `3145728` | Maximum multipart request size. |
| `NOTIFICATION_SCHEDULER_ENABLED` | No | `true` | Enables all scheduled delivery jobs. |
| `NOTIFICATION_REMINDER_SCAN_MS` | No | `60000` | Reminder scan interval. |
| `NOTIFICATION_GOAL_DEADLINE_SCAN_MS` | No | `3600000` | Goal deadline scan interval. |
| `NOTIFICATION_STREAK_WARNING_SCAN_MS` | No | `3600000` | Streak warning scan interval. |
| `NOTIFICATION_DAILY_SUMMARY_SCAN_MS` | No | `3600000` | Daily summary scan interval. |
| `NOTIFICATION_WEEKLY_SUMMARY_SCAN_MS` | No | `3600000` | Weekly summary scan interval. |
| `NOTIFICATION_INITIAL_DELAY_MS` | No | `10000` | Scheduler startup delay. |
| `NOTIFICATION_LOCK_LEASE_SECONDS` | No | `300` | Scheduler lease duration. |
| `NOTIFICATION_MISSED_WINDOW_MINUTES` | No | `30` | Late-delivery window. |
| `NOTIFICATION_GOAL_DEADLINE_DAYS` | No | `0,1,3,7` | Deadline warning offsets. |
| `NOTIFICATION_DAILY_SUMMARY_HOUR` | No | `21` | Daily summary hour (UTC). |
| `NOTIFICATION_WEEKLY_SUMMARY_DAY` | No | `SUNDAY` | Weekly summary day. |
| `NOTIFICATION_WEEKLY_SUMMARY_HOUR` | No | `20` | Weekly summary hour (UTC). |
| `NOTIFICATION_DELIVERY_RETENTION_DAYS` | No | `90` | Delivery audit retention. |
| `NOTIFICATION_DELIVERY_CLEANUP_SCAN_MS` | No | `86400000` | Retention cleanup interval. |
| `DB_POOL_SIZE` / `DB_MIN_IDLE` | No | `10` / `2` | Hikari pool sizing in `prod`. |
| `MYSQL_TEST_PASSWORD` | Verification only | none | Password used by `scripts/verify-mysql.ps1`. |

### Production profile

`SPRING_PROFILES_ACTIVE=prod` requires explicit `DATABASE_URL`, `DB_USERNAME`, `DB_PASSWORD`, `JWT_SECRET`, `APP_CORS_ALLOWED_ORIGINS`, and `AVATAR_STORAGE_DIR`. It disables verbose error output, keeps rate limiting on, and defaults to `DB_DDL_AUTO=validate`. It does not drop or rewrite tables. Use a reviewed external migration process to create and evolve production schemas.

## MySQL setup

Local throwaway container:

```powershell
docker run --name habitflow-mysql `
  -e MYSQL_ROOT_PASSWORD='LocalRoot!23' `
  -e MYSQL_DATABASE=habitflow `
  -p 3306:3306 `
  mysql:8.0
```

Or create the schema manually:

```sql
CREATE DATABASE habitflow
  CHARACTER SET utf8mb4
  COLLATE utf8mb4_unicode_ci;
```

The development profile uses `ddl-auto=update`, so the application creates/updates its tables on first run. Set `.env` accordingly:

```dotenv
DATABASE_URL=jdbc:mysql://localhost:3306/habitflow?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC&useUnicode=true&characterEncoding=UTF-8
DB_USERNAME=root
DB_PASSWORD=LocalRoot!23
JWT_SECRET=replace-with-your-own-long-random-secret
```

For a least-privilege development user, grant DDL plus DML on the `habitflow` schema; for `prod` with `validate`, only DML is needed.

## Start the backend

PowerShell (from `habitflow/backend`):

```powershell
$env:DATABASE_URL='jdbc:mysql://localhost:3306/habitflow?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC&useUnicode=true&characterEncoding=UTF-8'
$env:DB_USERNAME='root'
$env:DB_PASSWORD='LocalRoot!23'
$env:JWT_SECRET='replace-with-your-own-long-random-secret'
mvn -q spring-boot:run
```

macOS/Linux:

```bash
export DATABASE_URL='jdbc:mysql://localhost:3306/habitflow?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC&useUnicode=true&characterEncoding=UTF-8'
export DB_USERNAME=root
export DB_PASSWORD='LocalRoot!23'
export JWT_SECRET='replace-with-your-own-long-random-secret'
mvn -q spring-boot:run
```

The API listens on `http://localhost:8080`. Check `GET /api/v1/health` for `{"status":"UP","service":"habitflow-backend"}`.

## Start the frontend

From `habitflow/frontend`:

```bash
npm run dev
```

Open `http://localhost:5173`. The Vite dev server proxies `/api` to the backend on port 8080. Register a local account, then sign in.

## Routes

| Route | Purpose |
|---|---|
| `/` | Public landing page |
| `/login`, `/register` | Authentication |
| `/dashboard` | Overview, daily progress, quick actions |
| `/habits` | Habit CRUD, filters, categories, tracking panel |
| `/calendar` | Daily history and completion calendar |
| `/analytics` | Streak and consistency analytics |
| `/goals` | Goal creation and progress |
| `/achievements` | Achievement catalogue and unlocks |
| `/notifications` | Notification center |
| `/reminders` | Habit reminder management |
| `/settings` | Preferences, theme, avatar, optional browser alerts |
| `*` | Not found |

All routes except landing/login/register are protected. Because the token is memory-only, refreshing a protected page signs the user out.

## API reference

All endpoints are prefixed with `/api/v1`. Except `/auth/register`, `/auth/login`, and `/health`, requests require `Authorization: Bearer <accessToken>`. IDs are UUIDs; dates use ISO `YYYY-MM-DD`. Errors use a consistent payload: `{ "status", "message", "detail", "path", "fieldErrors" }`.

| Method | Path | Purpose |
|---|---|---|
| POST | `/auth/register` | Create account |
| POST | `/auth/login` | Obtain access token and profile |
| GET | `/auth/me` | Current profile from token |
| POST | `/auth/logout` | Acknowledge client-side token discard |
| GET | `/health` | Liveness check |
| GET/PUT | `/users/me` | Read/update profile |
| PUT | `/users/me/password` | Change password (invalidates older tokens) |
| POST/GET | `/users/me/avatar` | Upload/download avatar |
| GET/PUT | `/users/me/settings` | Read/update preferences |
| POST | `/habits` | Create habit |
| GET | `/habits` | Paginated list (`page`, `size`, `search`, `category`, `status`, `sortBy`, `direction`) |
| GET/PUT/DELETE | `/habits/{id}` | Read/update/delete habit |
| PATCH | `/habits/{id}/archive`, `/habits/{id}/restore` | Change habit status |
| POST/DELETE | `/habits/{id}/complete?date=YYYY-MM-DD` | Complete/undo completion |
| GET | `/habits/{id}/logs`, `/habits/{id}/streak` | Habit history and streak |
| GET | `/categories` | List built-in and custom categories |
| POST | `/categories` | Create custom category |
| PUT/DELETE | `/categories/{id}` | Update/delete (`?reassignTo=`) custom category |
| GET | `/tracking/today`, `/tracking/date?date=…` | Daily progress |
| GET | `/tracking/history?from=…&to=…` | Calendar-ready history |
| GET | `/streaks`, `/streaks/summary` | Per-habit and overall streaks |
| GET | `/analytics/overview`, `/trends`, `/habits`, `/summary` | Analytics with optional `from`, `to`, `period` |
| POST | `/goals` | Create goal |
| GET | `/goals`, `/goals/summary`, `/goals/{id}` | Goal list, summary, detail |
| PUT/DELETE | `/goals/{id}` | Update/delete goal |
| PATCH | `/goals/{id}/cancel` | Cancel goal |
| GET | `/achievements`, `/unlocked`, `/progress` | Catalogue, unlocks, progress |
| GET | `/gamification/profile`, `/gamification/leaderboard?limit=` | XP/level and privacy-safe ranking |
| GET | `/notifications`, `/notifications/unread-count` | Inbox and unread count |
| PATCH | `/notifications/{id}/read`, `/notifications/read-all` | Mark read |
| DELETE | `/notifications/{id}` | Delete notification |
| GET/POST | `/reminders` | List/create reminders |
| PUT/DELETE | `/reminders/{id}` | Update/delete reminder |
| PATCH | `/reminders/{id}/toggle?enabled=true|false` | Enable/disable reminder |

## Testing and verification

From `habitflow/backend`:

```bash
mvn -q clean test
```

From `habitflow/frontend`:

```bash
npm run typecheck
npm run build
node scripts/verify-routes.mjs
node scripts/verify-css.mjs
```

Real MySQL 8 verification uses a throwaway database and temporarily overrides the datasource; it does not modify repository config:

```powershell
cd habitflow
$env:MYSQL_TEST_PASSWORD='LocalRoot!23'
powershell -File scripts/verify-mysql.ps1 -Url 'jdbc:mysql://localhost:3306/habitflow_test?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC'
```

## Screenshots

Screenshots are captured from the actual locally running application and are optional documentation aids; none are generated or mocked. Captures from this verification run are in [`screenshots`](screenshots).

## Known limitations

- In-app notifications are database-backed only; no push or email delivery provider is configured.
- Browser alerts are optional local pop-ups and never replace the inbox.
- The auth rate limiter is in-memory per instance; multi-instance deployments need a shared limiter or gateway controls.
- No Flyway/Liquibase baseline is bundled; production schema changes require an external reviewed migration process.
- H2 tests do not reproduce MySQL gap locks or optimizer plans; run the MySQL verification script for schema compatibility.
- The access token is memory-only, so a full page refresh signs the user out.
- This project is intended for local portfolio use; no deployment or hosting configuration is included.
