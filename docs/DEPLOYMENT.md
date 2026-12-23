# Krikbuzz Live — Production Deployment Guide

This guide covers deploying **Krikbuzz Live** to **Railway** (Spring Boot backend + Managed PostgreSQL + Managed Redis) and **Vercel** (React/Vite PWA frontend) using the Google **Gemini API**.

> [!IMPORTANT]
> This repository is **prepared** for deployment. No paid cloud services have been provisioned or published automatically.

---

## 1. Architecture Overview

- **Frontend (Vercel):** Static Vite SPA + PWA (`frontend/`), served over HTTPS with SPA route fallback (`frontend/vercel.json`) and Service Worker (`sw.js`).
- **Backend (Railway):** Containerized Spring Boot 3.5.16 (`backend/Dockerfile` + `railway.toml`), listening on Railway's injected `PORT`.
- **Database (Railway Managed PostgreSQL 16+):** Flyway (`V1`–`V6`) automatically initializes schema, teams, players, and the permanent `demo` match on first boot.
- **Pub/Sub & Rate Limiting (Railway Managed Redis):** Optional for single-instance (`REDIS_ENABLED=false`), required for multi-instance (`REDIS_ENABLED=true`).
- **AI Provider (Google Gemini API):** Server-side only (`GEMINI_API_KEY` never exposed to Vercel/browser).

---

## 2. Backend Deployment on Railway

### Step 1: Provision Services
1. Create a new Railway project from your GitHub repository.
2. Add **PostgreSQL** and **Redis** plugins in the same Railway project.
3. Add a service for the backend; Railway detects `railway.toml` (`builder = "DOCKERFILE"`, `dockerfilePath = "backend/Dockerfile"`, `healthcheckPath = "/api/health"`).

### Step 2: Configure Backend Environment Variables (Railway)

| Variable | Required | Value / Railway Reference | Notes |
| --- | --- | --- | --- |
| `DB_URL` | Yes | `jdbc:postgresql://${{Postgres.PGHOST}}:${{Postgres.PGPORT}}/${{Postgres.PGDATABASE}}` | JDBC URL for Flyway & Hibernate |
| `DB_USERNAME` | Yes | `${{Postgres.PGUSER}}` | Managed Postgres user |
| `DB_PASSWORD` | Yes | `${{Postgres.PGPASSWORD}}` | Managed Postgres password |
| `JWT_SECRET` | Yes | *(32+ random bytes, base64)* | Generate with `openssl rand -base64 32` |
| `JWT_EXPIRATION_MINUTES` | No | `60` | Access token lifetime |
| `JWT_ISSUER` | No | `krikbuzz-live` | Expected `iss` claim |
| `CORS_ALLOWED_ORIGINS` | Yes | `https://your-app.vercel.app` | Comma-separated exact HTTPS origins (REST + `/ws`) |
| `ADMIN_EMAIL` | Recommended | `admin@yourdomain.com` | Idempotent initial `ADMIN` account |
| `ADMIN_PASSWORD` | Recommended | *(strong 12+ char password)* | Hashed with BCrypt (12) on startup |
| `ADMIN_NAME` | No | `Krikbuzz Admin` | Display name |
| `SIMULATOR_ENABLED` | Yes | `true` (Instance 1 only) / `false` (extra replicas) | Keep exactly one scheduled simulator active |
| `SIMULATOR_INTERVAL_MS` | No | `2000` | 2-second delivery interval (<= 3s requirement) |
| `REDIS_ENABLED` | Yes (multi) | `true` (or `false` for single instance) | Enables Lettuce Pub/Sub & Lua rate limiters |
| `REDIS_URL` | If Redis enabled | `${{Redis.REDIS_URL}}` | Supports `redis://` and `rediss://` TLS |
| `REDIS_LEADER_LOCK_ENABLED` | No | `true` | Distributed simulator tick lease |
| `GEMINI_API_KEY` | Yes | *(your Gemini API key)* | Server-side only |
| `GEMINI_MODEL` | No | `gemini-3.5-flash-lite` | Configurable Gemini model |
| `GEMINI_REQUEST_TIMEOUT_MS` | No | `8000` | HTTP read timeout |
| `AI_COMMENTARY_ENABLED` | No | `true` | Async batched commentary worker |
| `AI_COMMENTARY_BATCH_SIZE` | No | `10` | Balls per Gemini batch |
| `AI_COMMENTARY_MAX_WAIT_MS` | No | `15000` | Max wait before partial batch flush |
| `AI_COMMENTARY_MAX_CONCURRENT_REQUESTS` | No | `2` | Bounded commentary concurrency |
| `AI_ASK_RATE_LIMIT_PER_MINUTE` | No | `5` | Per-user Ask limit |

> [!NOTE]
> Railway automatically injects `PORT`; [application.yml](file:///c:/Users/Ajay/Projects/krikbuzz-live/backend/src/main/resources/application.yml) binds `server.port: ${PORT:${SERVER_PORT:8080}}`.

---

## 3. Frontend Deployment on Vercel

1. Import the repository into Vercel and set **Root Directory** to `frontend`.
2. Framework Preset: **Vite** (`npm run build`, output directory `dist`).
3. [frontend/vercel.json](file:///c:/Users/Ajay/Projects/krikbuzz-live/frontend/vercel.json) configures SPA fallback (`/index.html`), `no-cache` for `/sw.js`, `manifest+json` headers, and immutable asset caching.
4. Set **Build-Time Environment Variables** in Vercel:

| Variable | Value | Notes |
| --- | --- | --- |
| `VITE_API_BASE_URL` | `https://your-backend.up.railway.app` | HTTPS backend URL (no trailing slash) |
| `VITE_WS_BASE_URL` | `wss://your-backend.up.railway.app` | Secure WSS URL (auto-derived from `https://` if omitted) |

---

## 4. Hosting Resources & Gemini Quota Requirements

- **Backend Container (Railway):** Minimum `512 MB`–`1 GB` RAM (`-XX:MaxRAMPercentage=75.0`), 1 vCPU. Supports ~50–1,000+ concurrent WebSockets cleanly.
- **PostgreSQL:** `256 MB`–`1 GB` RAM; Flyway `V1`–`V6` runs automatically on startup. Ensure `ddl-auto: validate` remains enabled.
- **Gemini API Quota:** At `SIMULATOR_INTERVAL_MS=2000` (30 balls/min = 43,200/day), `AI_COMMENTARY_BATCH_SIZE=10` reduces commentary calls to ~3 RPM (~4,320 RPD) plus interactive chat moderation and Ask requests. Ensure your Gemini project tier covers ~5,000+ RPD for continuous 24/7 AI commentary; otherwise simulation and ball delivery continue uninterrupted with rule-based fallback summaries.

---

## 5. Post-Deployment Verification

Run against the deployed HTTPS backend URL:

```powershell
# 1. Verify health endpoint
Invoke-RestMethod -Uri "https://your-backend.up.railway.app/api/health"

# 2. Verify match and Flyway seed data
Invoke-RestMethod -Uri "https://your-backend.up.railway.app/api/matches/demo"

# 3. Run 50-client WSS load & AI commentary soak verification (e.g. 15 minutes = 900s)
node scripts/prod-soak-and-ws-verify.mjs --url https://your-backend.up.railway.app --clients 50 --deliveries 20 --soakSeconds 900
```
