# Krikbuzz Live

An AI-powered real-time cricket match centre built for a full-stack developer competition.

> **Current Phase:** Phase 3 — Secure Authentication & Role-Based Access.
> PostgreSQL 18.6 schema (Flyway `V1`–`V3`), JWT authentication (`POST /api/auth/signup`, `POST /api/auth/login`, `GET /api/auth/me`), database-backed RBAC (`FAN` / `ADMIN`), admin provisioning, and React auth pages (`/login`, `/signup`) are implemented. Match APIs, simulator, WebSocket, predictions, chat, and AI are planned for upcoming phases.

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
| `GEMINI_API_KEY` | Google Gemini API key *(Phase 3+)* | *(your API key)* |
| `REDIS_URL` | Redis Pub/Sub URL *(later phase)* | `redis://localhost:6379` |
| `VITE_API_BASE_URL` | Backend base URL for Vite frontend | `http://localhost:8080` |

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
| Match feed, simulator & Native WebSocket | Planned (Phase 4+) | `/ws?matchId=demo&since=<seq>` |
| Predictions, leaderboard, chat, Gemini AI | Planned (Phase 4+) | Contract documented in `ARCHITECTURE.md` |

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

## AI Usage Log

- **Phase 1:** Used AI coding assistant to scaffold the Spring Boot 3.5.16 + Maven Wrapper backend, React 19 + Vite + Tailwind CSS v4 frontend, automated unit/integration tests, and architectural documentation. All generated files, configurations, and test suites were reviewed and verified locally via Maven and npm builds/tests.
- **Phase 3:** Used AI coding assistant to implement Spring Security OAuth2 Resource Server HS256 JWT auth, BCrypt (strength 12), `AuthController`/`AuthService`/`AdminInitializer`, React `AuthContext` + `/login` and `/signup` pages, and PostgreSQL + Vitest security test suites. All tests and builds were verified locally.
