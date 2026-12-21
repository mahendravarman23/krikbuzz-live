# Krikbuzz Live — Architecture

> **Scope Note:** This document describes both the **Phase 1 foundation (implemented)** and the **target architecture & API contract (planned for Phase 2+)**. Each section explicitly marks what is currently implemented versus planned.

## System Architecture

```mermaid
flowchart LR
    Client["React + Vite Frontend (Port 5173)"]
    REST["Spring Boot REST API (Port 8080)"]
    WS["Native WebSocket Handler (/ws) - Planned"]
    Sec["Spring Security (Stateless) - Phase 1 Baseline"]
    Sim["Ball-by-Ball Match Simulator - Planned"]
    DB["PostgreSQL 18.6 + Flyway"]
    Redis["Redis Pub/Sub - Later Phase"]
    Gemini["Google Gemini API - Planned"]

    Client -- "HTTP /api/*" --> Sec
    Sec --> REST
    Client <-- "WS /ws?matchId=demo&since=seq" --> WS
    REST --> DB
    Sim --> DB
    Sim --> WS
    WS -. "Multi-instance fan-out" .-> Redis
    REST -- "Grounded match context" --> Gemini
```

## Responsibilities

### Frontend (`frontend/`)
- **Implemented (Phase 1):**
  - Typed HTTP client (`apiClient.ts`, `healthService.ts`) using `VITE_API_BASE_URL`.
  - Reactive health check hook (`useHealthCheck.ts`) handling `loading`, `connected`, `error`, and manual retry.
  - Responsive layout (`MainLayout.tsx`) and status card (`HealthStatusCard.tsx`).
- **Planned (Phase 2+):**
  - Match centre dashboard for the always-live `demo` match and other fixtures.
  - Native `WebSocket` client with sequence tracking (`since=<seq>`) and automatic reconnect.
  - Over-by-over predictions, live leaderboard, fan chat, and Gemini AI "Ask the Match" panel.

### Backend (`backend/`)
- **Implemented (Phase 1):**
  - `HealthController`: exposes `GET /api/health` returning `{"status":"ok"}`.
  - `SecurityConfig`: stateless Spring Security permitting only `GET /api/health` and returning `401 Unauthorized` for all unauthenticated requests to unfinished routes.
  - `CorsProperties`: restricts CORS to configured local origin (`http://localhost:5173`).
  - `GlobalExceptionHandler`: returns structured JSON errors without exposing stack traces.
  - Flyway configuration and baseline migration (`V1__foundation_init.sql`).
- **Planned (Phase 2+):**
  - JWT authentication filter and user registration/login.
  - Ball-by-ball match simulator generating realistic cricket deliveries for match `demo`.
  - Native WebSocket server (`/ws`) broadcasting deliveries and handling `since=<seq>` replay.
  - Prediction scoring engine, leaderboard aggregation, chat persistence, and Gemini AI grounding.

## API Contract

### Implemented Endpoints (Phase 1)

| Method | Path | Auth | Description | Response |
| --- | --- | --- | --- | --- |
| `GET` | `/api/health` | Public | Liveness & connectivity probe | `200 OK` `{"status":"ok"}` |

### Planned REST Endpoints (Phase 2+ — Not Yet Implemented)

| Method | Path | Auth | Description |
| --- | --- | --- | --- |
| `POST` | `/api/auth/signup` | Public | Register a new user account |
| `POST` | `/api/auth/login` | Public | Authenticate user and issue JWT |
| `GET` | `/api/matches` | Public / Auth TBD | List active and upcoming matches (includes `demo`) |
| `GET` | `/api/matches/:id/balls?since=<seq>` | Public / Auth TBD | Fetch ordered ball events with sequence number `> seq` |
| `POST` | `/api/matches/:id/predictions` | JWT Required | Submit a ball/over prediction |
| `GET` | `/api/matches/:id/leaderboard` | Public / Auth TBD | Retrieve ranked prediction scores for a match |
| `POST` | `/api/matches/:id/chat` | JWT Required | Post a live match chat message |
| `POST` | `/api/matches/:id/ask` | JWT Required | Ask Gemini AI a question grounded in live match state |
| `POST` | `/api/matches/:id/simulate` | Auth / Admin | Trigger or advance simulated match deliveries |

### Planned Native WebSocket Endpoint (Phase 2+ — Not Yet Implemented)

```text
ws://localhost:8080/ws?matchId=<id>&since=<seq>
```

- **Protocol:** Native WebSocket (`org.springframework.web.socket.WebSocketHandler`) — **not** STOMP or Socket.IO, preserving direct compatibility with standard WebSocket clients and competition test harnesses.
- **Always-Live Demo Match:** `matchId=demo` is reserved for the continuous live demo match.

## Proposed Data Model (Planned for Phase 2+)

```mermaid
erDiagram
    USERS ||--o{ PREDICTIONS : places
    USERS ||--o{ CHAT_MESSAGES : sends
    MATCHES ||--o{ BALL_EVENTS : contains
    MATCHES ||--o{ PREDICTIONS : receives
    MATCHES ||--o{ CHAT_MESSAGES : hosts

    USERS {
        uuid id PK
        string username
        string email
        string password_hash
        timestamp created_at
    }
    MATCHES {
        string id PK
        string title
        string status
        string batting_team
        string bowling_team
        int current_seq
    }
    BALL_EVENTS {
        bigint id PK
        string match_id FK
        int seq
        int over_number
        int ball_number
        int runs
        boolean is_wicket
        string commentary
        timestamp created_at
    }
    PREDICTIONS {
        uuid id PK
        string match_id FK
        uuid user_id FK
        int target_seq
        string predicted_outcome
        int points_awarded
    }
    CHAT_MESSAGES {
        uuid id PK
        string match_id FK
        uuid user_id FK
        string message
        timestamp created_at
    }
```

## Proposed WebSocket Reconnect Mechanism (Planned)

1. The frontend tracks the highest `seq` number received for the active `matchId`.
2. On disconnect (network drop or server restart), the client schedules a reconnect with exponential backoff + jitter.
3. Upon reconnecting to `/ws?matchId=<id>&since=<lastSeq>`, the backend queries `BALL_EVENTS` where `seq > lastSeq` and replays missed events in order before streaming new live deliveries.
4. If WebSocket upgrades are blocked by a proxy, the client can fall back to polling `GET /api/matches/:id/balls?since=<lastSeq>`.

## Proposed AI Grounding Strategy (Planned)

1. When a user calls `POST /api/matches/:id/ask`, the backend loads the authoritative match summary and the latest $N$ `BALL_EVENTS` from PostgreSQL.
2. The backend constructs a structured prompt containing only verified scoreboard state, recent over commentary, and run-rate metrics—preventing hallucinated scores.
3. The backend calls the Gemini API using `GEMINI_API_KEY` (server-side only, never exposed to the browser) and returns a concise, grounded tactical answer.

## Initial Design Decisions & Trade-offs

- **Native WebSocket over STOMP/Socket.IO:** Simpler wire protocol, zero extra client framing overhead, and direct compatibility with competition WebSocket tests. Trade-off: we implement our own lightweight JSON message envelope and `since=<seq>` replay logic.
- **Spring Boot 3.5.16 + Flyway + PostgreSQL:** Mature, production-grade Java 17 stack with deterministic schema migrations (`ddl-auto: validate` in runtime, Flyway owning DDL).
- **Isolated Test Profile (`application-test.yml`):** Excludes JDBC/JPA/Flyway autoconfiguration during Phase 1 unit/WebMvc tests so CI and local `.\mvnw.cmd clean test` pass without requiring production or local DB credentials.
- **Tailwind CSS v4 (`@tailwindcss/vite`):** Zero-config CSS-first setup with fast Vite HMR.
