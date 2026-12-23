# Krikbuzz Live

An AI-powered real-time cricket match centre built for a full-stack developer competition.

> **Current Phase:** Phase 8 — Real-Time Fan Chat, Rate Limiting & AI Moderation.
> Authenticated fan chat (`POST /api/matches/:id/chat`, `GET /api/matches/:id/chat`), sliding-window rate limiter (5 attempts / 10s / user), Gemini `gemini-3.5-flash-lite` structured JSON moderation (`422` on abuse, fail-closed `503` on outage), `type: "chat"` WebSocket multiplexing, and React `ChatPanel` are implemented and verified. AI ball commentary, Ask the Match, and Redis Pub/Sub are planned for upcoming phases.

## Tech Stack

- **Frontend:** React 19, Vite 6, TypeScript, Tailwind CSS v4, React Router, Lucide React
- **Frontend Testing:** Vitest, React Testing Library, jsdom
- **Backend:** Java 17, Spring Boot 3.5.16, Maven Wrapper (`mvnw` / `mvnw.cmd`)
- **Backend Modules:** Spring Web, Spring Data JPA, Spring Security, Validation, Native WebSocket, Flyway, PostgreSQL Driver
- **Database & Infra:** PostgreSQL 18.6, Flyway migrations, Redis Pub/Sub (planned), Gemini API (planned)

## Prerequisites

- **Java:** 17+
- **Node.js:** 24.x (with `npm` 11.x)
- **PostgreSQL:** 18.6 (see [docs/postgres-setup.md](docs/postgres-setup.md))
- **Git:** 2.x

> Global Maven is **not** required; use the included Maven Wrapper (`.\mvnw.cmd` on Windows, `./mvnw` on Linux/macOS).

## Repository Structure

```text
krikbuzz-live/
  frontend/          # React + Vite + TypeScript client (port 5173)
  backend/           # Spring Boot 3.5.x API & WebSocket server (port 8080)
  docs/              # Setup guides and phase documentation
  .env.example       # Safe placeholder environment variables
  .gitignore         # Excludes .env, build artifacts, node_modules, target/
  ARCHITECTURE.md    # System architecture, API contract, and design decisions
  README.md          # Project overview and local runbook
```

## Environment Variables

Copy `.env.example` to `.env` at the repository root (never commit `.env`):

| Variable | Purpose | Default / Example |
| --- | --- | --- |
| `DB_URL` | PostgreSQL JDBC connection string | `jdbc:postgresql://localhost:5432/krikbuzz_live` |
| `DB_USERNAME` | PostgreSQL username | `postgres` |
| `DB_PASSWORD` | PostgreSQL password | *(set locally, never commit)* |
| `SERVER_PORT` | Backend HTTP port | `8080` |
| `CORS_ALLOWED_ORIGINS` | Allowed frontend origin(s) for CORS | `http://localhost:5173` |
| `JWT_SECRET` | HS256 signing secret (minimum 32 bytes / 256 bits) | *(generate locally; required at startup)* |
| `JWT_EXPIRATION_MINUTES` | Access token lifetime in minutes | `60` |
| `JWT_ISSUER` | Expected JWT `iss` claim | `krikbuzz-live` |
| `ADMIN_EMAIL` | Optional initial admin email | *(unset)* |
| `ADMIN_PASSWORD` | Optional initial admin password (8–72 UTF-8 bytes) | *(unset)* |
| `ADMIN_NAME` | Optional initial admin display name | `Krikbuzz Admin` |
| `SIMULATOR_ENABLED` | Enable automatic 2-second match simulator | `true` |
| `SIMULATOR_INTERVAL_MS` | Delay between simulated deliveries in ms | `2000` |
| `GEMINI_API_KEY` | Google Gemini API key (server-side only) | *(set locally, never commit)* |
| `GEMINI_MODEL` | Gemini model for moderation/AI | `gemini-3.5-flash-lite` |
| `GEMINI_BASE_URL` | Gemini REST API base URL | `https://generativelanguage.googleapis.com/v1beta` |
| `GEMINI_CONNECT_TIMEOUT_MS` | Gemini HTTP connect timeout (ms) | `2000` |
| `GEMINI_REQUEST_TIMEOUT_MS` | Gemini HTTP read timeout (ms) | `4000` |
| `REDIS_URL` | Redis Pub/Sub URL *(later phase)* | `redis://localhost:6379` |
| `VITE_API_BASE_URL` | Backend base URL for Vite frontend | `http://localhost:8080` |
| `VITE_WS_BASE_URL` | Native WebSocket base URL (`ws://` local, `wss://` prod) | `ws://localhost:8080` |

### How Environment Variables Are Loaded on Windows (PowerShell 5.1)

- **Backend (Spring Boot):** Spring Boot reads OS environment variables directly (`${DB_URL}`, `${DB_USERNAME}`, `${DB_PASSWORD}`, etc.) in `backend/src/main/resources/application.yml`. Before starting the backend in PowerShell 5.1, load `.env` into your current session:
  ```powershell
  Get-Content .env | Where-Object { $_ -and $_ -notmatch '^#' } | ForEach-Object {
    $name, $value = $_ -split '=', 2
    [System.Environment]::SetEnvironmentVariable($name.Trim(), $value.Trim(), 'Process')
  }
  ```
- **Frontend (Vite):** Vite automatically loads variables prefixed with `VITE_` from `frontend/.env` (or `frontend/.env.local`). Copy `VITE_API_BASE_URL=http://localhost:8080` into `frontend/.env` if overriding the default.

## Local Installation & Startup

### 1. Database Setup

Follow [docs/postgres-setup.md](docs/postgres-setup.md) to create the `krikbuzz_live` database and configure your local credentials.

### 2. Start the Backend (Port 8080)

```powershell
cd backend
.\mvnw.cmd spring-boot:run
```

Verify health endpoint:
```powershell
Invoke-RestMethod -Uri "http://localhost:8080/api/health"
# Expected: @{status=ok}
```

### 3. Start the Frontend (Port 5173)

```powershell
cd frontend
npm install
npm run dev
```

Open `http://localhost:5173` in your browser to see the Krikbuzz Live foundation page and live backend connectivity status.

## Current Feature Status

| Feature | Status | Notes |
| --- | --- | --- |
| Monorepo & configuration | **Implemented** | `.gitignore`, `.env.example`, `docs/postgres-setup.md` |
| `GET /api/health` | **Implemented** | Returns HTTP 200 `{"status":"ok"}` without auth |
| Spring Security baseline | **Implemented** | Stateless, permits `/api/health`, locks down all other routes |
| Restricted local CORS | **Implemented** | Allows `http://localhost:5173` via `CORS_ALLOWED_ORIGINS` |
| Frontend foundation UI | **Implemented** | Typed `fetchHealthStatus` client with loading, connected, error, retry states |
| Flyway schema (`V1`–`V3`) & seed data | **Implemented** | 10 tables, 2 fictional teams (11 players each), `demo` match (10 overs/innings) |
| JPA entities & repositories | **Implemented** | Strict `ddl-auto: validate`, `Instant` UTC timestamps, paginated queries |
| PostgreSQL 18.6 integration tests | **Implemented** | Runs against isolated `krikbuzz_live_test` DB when `DB_PASSWORD` is set |
| Auth (`signup`, `login`, `me`, JWT, RBAC) | **Implemented** | HS256 JWT, BCrypt (work factor 12), DB-backed `FAN` / `ADMIN` roles, `/login` & `/signup` UI |
| Admin provisioning | **Implemented** | Env-based `AdminInitializer` (idempotent, never promotes `FAN`) |
| Match feed, replay & simulator | **Implemented** | Self-running 2s scheduler, `GET /api/matches`, `/:id`, `/:id/balls?since=`, `POST /:id/simulate` (ADMIN) |
| Native WebSocket (`/ws`) & replay | **Implemented** | `/ws?matchId=demo&since=<seq>`, ordered after-commit broadcast, batched replay, 50-client load test verified |
| Live Match Centre UI | **Implemented** | Scoreboard, scorecards, recent deliveries, ball-by-ball feed, native WebSocket + exponential backoff, ADMIN simulate button |
| Over predictions & leaderboard | **Implemented** | `POST /api/matches/:id/predictions`, `GET /predictions/me`, `GET /leaderboard`, atomic lock/score/void |
| Fan chat, rate limit & AI moderation | **Implemented** | `POST/GET /api/matches/:id/chat`, 5/10s sliding window (`429`), Gemini moderation (`422`/`503`), WS `type: "chat"` |
| AI commentary & Ask the Match | **Implemented** | Async batched Gemini commentary (`type: "commentary"`), grounded `POST /api/matches/:id/ask`, 5/min rate limit |
| Broadcast UI/UX & Accessibility | **Implemented** | Simulated Demo badge, `MatchSectionNav` jump links, chase progress bar, skip-to-content link, WCAG AA dark theme |
| Redis Pub/Sub Scaling & Leader Lock | **Implemented** | Cross-instance Pub/Sub (`BALL`, `COMMENTARY`, `CHAT`, `LEADERBOARD`, `INNINGS_SUMMARY`), Lua rate limits, DB reconciliation |
| AI Innings Summaries (G2) | **Implemented** | `V6` `innings_summaries`, async 3-highlight Gemini generation + grounded validation + honest `FALLBACK` |
| PWA & Offline Scorecard | **Implemented** | `manifest.webmanifest`, `sw.js`, cached public scorecard with `OFFLINE — Cached scorecard (not live)` + online replay |
| Voice Ask the Match | **Implemented** | Optional browser `SpeechRecognition` mic button populating question input before confirmation |
| Wicket Web Push (VAPID) | Deferred | Secondary bonus feature not implemented in this phase |

## Testing & Build Commands

### Backend
```powershell
cd backend
.\mvnw.cmd clean test
.\mvnw.cmd package
```
Backend tests use the isolated `test` profile (`src/test/resources/application-test.yml`) so they run without requiring live PostgreSQL credentials.

### Frontend
```powershell
cd frontend
npm run test
npm run build
```

### 50-Client WebSocket Load & Reconnect Test
```powershell
node scripts/ws-load-test.mjs --url http://localhost:8080 --clients 50 --deliveries 20
```
- **Single-Instance Benchmark (50 clients × 20 deliveries):** `1000/1000` receipts, `0` missing, `0` duplicates, `0` out-of-order, `p50=12ms`, `p95=23ms`, `p99=52ms`, `max=52ms`.
- **Two-Instance Redis Pub/Sub Benchmark (`8081` + `8082`, 25 + 25 clients × 20 live deliveries):** `1000/1000` receipts, `0` missing, `0` duplicates, `0` out-of-order, `p50=14ms`, `p95=45ms`, `p99=117ms`, `max=118ms`, cross-instance reconnect `10/10` strictly increasing, distributed rate limit `429` on 6th attempt across `8081`/`8082`.

### Two-Instance Local Startup (PowerShell 5.1)
Requires PostgreSQL and Redis running (e.g. `redis://localhost:6379`):
```powershell
# Terminal 1 (Simulator + WebSocket Instance A on 8081)
$env:SERVER_PORT="8081"; $env:SIMULATOR_ENABLED="true"; $env:REDIS_ENABLED="true"; $env:REDIS_URL="redis://localhost:6379"
cd backend; .\mvnw.cmd spring-boot:run

# Terminal 2 (WebSocket Instance B on 8082)
$env:SERVER_PORT="8082"; $env:SIMULATOR_ENABLED="false"; $env:REDIS_ENABLED="true"; $env:REDIS_URL="redis://localhost:6379"
cd backend; .\mvnw.cmd spring-boot:run
```

## AI Usage Log

- **Phase 1:** Used AI coding assistant to scaffold the Spring Boot 3.5.16 + Maven Wrapper backend, React 19 + Vite + Tailwind CSS v4 frontend, automated unit/integration tests, and architectural documentation. All generated files, configurations, and test suites were reviewed and verified locally via Maven and npm builds/tests.
- **Phase 5:** Used AI coding assistant to build the responsive deep-navy/teal Match Centre UI (`MatchCentrePage`, `LiveScoreboard`, `RecentDeliveries`, `BattingScorecard`, `BowlingScorecard`, `BallByBallFeed`, `ConnectionStatus`, `MatchHeader`, `MatchResult`), `useLiveMatch` interim REST polling hook with `matchId:seq` deduplication and stale-snapshot protection, and Vitest + React Testing Library tests.
- **Phase 6:** Used AI coding assistant to implement `WebSocketConfig`, `MatchHandshakeInterceptor`, `MatchWebSocketHandler`, `MatchWebSocketHub`, `WebSocketSessionClient`, `BallBroadcastListener`, frontend `matchSocket.ts` + `useLiveMatch.ts` native WebSocket client, `WebSocketIntegrationTest`, and `scripts/ws-load-test.mjs`. All tests and the 50-client load benchmark were executed locally.
- **Phase 7:** Used AI coding assistant to implement `PredictionScoringRules`, `PredictionScoringService`, `PredictionService`, `PredictionController`, `LeaderboardService`, `LeaderboardController`, `BallResponse.leaderboardChanged`, React `PredictionCard`/`PredictionHistory`/`Leaderboard` components, and PostgreSQL concurrency + Vitest integration tests.
- **Phase 8:** Used AI coding assistant to implement `ChatRateLimiter` (5/10s sliding window), `GeminiClient` (`RestClient` + `x-goog-api-key` + `gemini-3.5-flash-lite`), `ModerationService` (structured JSON + fail-closed `503`), `ChatService`/`ChatController`, `type: "chat"` WebSocket multiplexing, React `ChatPanel`/`ChatComposer`, and backend/frontend tests.
- **Phase 9:** Used AI coding assistant to implement `V5__ai_commentary_fields.sql`, `CommentaryProperties`/`CommentaryInput`/`CommentaryValidator`/`CommentaryService`/`CommentaryWorker`, `type: "commentary"` WebSocket updates, `AskProperties`/`AskRateLimiter`/`AskSnapshotLoader`/`AskService`/`AskController` (`POST /api/matches/:id/ask`), React `AskMatchPanel` + `BallByBallFeed` AI/pending distinction, and unit/integration/live Gemini + 50-client WebSocket regression verification.
- **Phase 10:** Used AI coding assistant to refine the broadcast UI/UX and accessibility (`MainLayout` skip-to-content link and main landmark, `MatchHeader` `Simulated Demo` badge, `LiveScoreboard` chase progress bar, `MatchSectionNav` accessible section links with `scroll-mt-24`, `AccessibilityAndLayout.test.tsx`), verify all remaining Ask the Match questions against live PostgreSQL state, and re-run frontend, backend, and 50-client WebSocket regression checks.
- **Phase 11:** Used AI coding assistant to implement Redis Pub/Sub cross-instance broadcasting (`RedisConfig`, `RedisMatchPublisher`, `RedisMatchSubscriber`, `RedisSimulatorLeaderService`, `RedisHealthTracker`, `RedisSlidingWindowRateLimiter`), `V6__innings_summaries_and_push.sql` + `InningsSummaryService`/`InningsSummaryController`, PWA (`manifest.webmanifest`, `sw.js`, offline scorecard cache in `useLiveMatch`), Voice Ask (`AskMatchPanel`), `RedisAndInningsSummaryIntegrationTest`, and two-instance (`8081` + `8082`) 50-client WebSocket verification.
- **Phase 12:** Used AI coding assistant to fix `sw.js` production JS/CSS precaching and navigation fallback, execute the full security/secret/dependency audit, run `.\mvnw.cmd clean verify`, `npm run test`, `npm run build`, headless Chrome responsive (`360px`–`1440px`) + PWA offline-reload verification, live API/AI/restart persistence checks, and author [docs/TEST_REPORT.md](docs/TEST_REPORT.md).
- **Phase 13:** Used AI coding assistant to prepare production deployment artifacts (`backend/Dockerfile`, `backend/.dockerignore`, `railway.toml`, `frontend/vercel.json`, `PORT` binding in `application.yml`, `scripts/prod-soak-and-ws-verify.mjs`, and [docs/DEPLOYMENT.md](docs/DEPLOYMENT.md)).
