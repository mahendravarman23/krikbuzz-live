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

## Real-Time Fan Chat, Rate Limiting & AI Moderation (Implemented in Phase 8)

```mermaid
flowchart LR
    Fan["Authenticated Fan"]
    Ctrl["ChatController (POST /api/matches/:id/chat)"]
    RL["ChatRateLimiter (5 req / 10s / user)"]
    Mod["ModerationService -> GeminiClient (gemini-3.5-flash-lite)"]
    DB["PostgreSQL (chat_messages)"]
    Hub["MatchWebSocketHub (type: chat)"]

    Fan -- "Bearer JWT + text" --> Ctrl
    Ctrl --> RL
    RL -- "Allowed" --> Mod
    RL -- "Exceeded" --> Fan429["HTTP 429 + Retry-After"]
    Mod -- "Disallowed" --> Fan422["HTTP 422"]
    Mod -- "Outage / Invalid JSON" --> Fan503["HTTP 503 (Fail-Closed)"]
    Mod -- "SAFE (Outside DB Tx)" --> DB
    DB -- "AFTER_COMMIT" --> Hub
```

- **Sliding-Window Rate Limiter:** `ChatRateLimiter` maintains a bounded `ConcurrentHashMap<UUID, UserWindow>` synchronized per user, evicting expired timestamps (`<= now - 10_000ms`) and counting moderation-rejected attempts to protect the AI quota. Multi-instance hosting will require Redis-backed rate limiting.
- **Fail-Closed AI Moderation:** `GeminiClient` calls `gemini-3.5-flash-lite` via `RestClient` with `x-goog-api-key` header, `2s` connect / `4s` read timeouts, bounded `Semaphore(8)`, and strict JSON `responseSchema`. External calls execute strictly outside database transactions so chat moderation never holds match locks or delays cricket ball delivery.
- **WebSocket Multiplexing:** Approved chat messages emit `ChatCommittedEvent` `AFTER_COMMIT` and broadcast `{"type":"chat",...}` through `WebSocketSessionClient.enqueueChat`, completely isolated from ball `seq` and `lastContiguousSeq`.

## Over Predictions & Live Leaderboard (Implemented in Phase 7)

- **Prediction Window & Race Safety:** Both `PredictionService.submitPrediction` and `MatchSimulationService.simulateNextDelivery` acquire `PESSIMISTIC_WRITE` (`SELECT ... FOR UPDATE`) on the `matches` row. An over is open only when `currentOverDeliveries == 0` (meaning not even a wide or no-ball has been attempted yet). Once the first delivery starts, `PENDING` predictions for that over transition atomically to `LOCKED` (`lockPendingForOver`).
- **Scoring Matrix & Extras:** `PredictionScoringRules` maps total over runs (including batter runs, wides, no-balls, byes, and leg-byes) to index `0` (`0-5`), `1` (`6-10`), or `2` (`11+`). Exact bucket match awards `10` pts, adjacent (`|diff| == 1`) awards `3` pts, and non-adjacent awards `0` pts.
- **Idempotent Scoring & Incomplete-Over Policy:** When the 6th legal ball completes an over, `scoreCompletedOver` scores `LOCKED` predictions (`status -> SCORED`), updates cumulative `leaderboard` totals in the same transaction, and sets `BallResponse.leaderboardChanged = true` so connected clients refresh `GET /api/matches/:id/leaderboard` only when scores change. If an innings finishes early (all-out or target reached), `voidUnscoredForCompletedInnings` marks any remaining `PENDING` or `LOCKED` predictions `VOID` (0 points, excluded from `predictions_count`).

## Native WebSocket Hub & Reconnection Replay (Implemented in Phase 6)

```mermaid
flowchart LR
    Sim["MatchSimulationService (@Transactional)"]
    Listener["BallBroadcastListener (@TransactionalEventListener AFTER_COMMIT)"]
    Hub["MatchWebSocketHub (Per-Match Ordered Dispatcher)"]
    DB["PostgreSQL (balls)"]
    Writer["WebSocketSessionClient (Bounded Queue + Serial Writer)"]
    Client["React useLiveMatch / Node.js Client"]

    Sim -- "BallCommittedEvent" --> Listener
    Listener -- "Async notify" --> Hub
    Hub -- "Batched replay / gap recovery" --> DB
    Hub -- "Single serialized JSON per ball" --> Writer
    Writer -- "WS /ws?matchId=demo&since=seq" --> Client
```

- **After-Commit Ordered Dispatch:** `BallBroadcastListener` triggers `MatchWebSocketHub.notifyBallCommittedAsync` strictly `AFTER_COMMIT` so rolled-back transactions never broadcast and DB transactions never wait on socket I/O. Per-match `contiguousBroadcastSeq` guarantees contiguous ascending dispatch even if concurrent `AFTER_COMMIT` callbacks arrive out of order (fetching any missing range from PostgreSQL once per match, not once per client).
- **Race-Condition-Free Replay Handover:**
  1. Register session in `REPLAYING` mode and atomically capture `highWaterSeq`.
  2. Stream `since < seq <= highWaterSeq` from PostgreSQL in batches of 200 (`findReplayBallsRange` on `idx_balls_match_seq`).
  3. Any live events arriving during replay are buffered in `replayBuffer` (max 512).
  4. Atomically drain `replayBuffer` (`seq > lastEnqueuedSeq`) into the bounded `outboundQueue` (256) and flip `mode = LIVE`.
- **Per-Session Backpressure:** `WebSocketSessionClient` uses a bounded `ArrayBlockingQueue(256)` + `ConcurrentWebSocketSessionDecorator` (`2000ms` send limit) drained by a shared 8-thread `writerExecutor`. Slow consumers that overflow the queue are closed with `POLICY_VIOLATION` so they reconnect with `since=<lastContiguousSeq>` without blocking fast clients.
- **Frontend Reconnect & Degraded Fallback:** `useLiveMatch` tracks `lastContiguousSeqRef`, reconnects with exponential backoff + jitter (`1s`..`15s`), handles browser `online`/`offline` events, and enables degraded 4s REST fallback polling only while disconnected (stopping immediately upon socket recovery).
- **Scaling to 100,000 Fans (Future Multi-Instance):** A single JVM's TCP file descriptors, heap for 100k `ArrayBlockingQueue`s, and NIC bandwidth would saturate first. Scaling to 100,000+ fans requires horizontal WebSocket edge instances behind an L7 load balancer (sticky or stateless), Redis Pub/Sub to fan out `BallCommittedEvent`s across instances, and keeping PostgreSQL strictly as the authoritative replay store.

## Frontend Match Centre & Native WebSocket Client (Phase 5–6)

- **Component Hierarchy:** `MatchCentrePage` composes `ConnectionStatus`, `MatchHeader` (with ADMIN-only `Simulate next ball`), `MatchResult` (previous cycle summary), `LiveScoreboard` (scoreboard, chase target/RRR, striker/non-striker/bowler), `RecentDeliveries`, `BattingScorecard`, `BowlingScorecard`, and `BallByBallFeed` (rule-based descriptions until Phase 9 AI commentary).
- **State & Cursor Separation (`useLiveMatch.ts`):**
  - Initial load fetches `GET /api/matches/demo` and then `GET /api/matches/demo/balls?since=max(0, lastSeq - 60)` to bound initial payload size.
  - Subsequent 2-second non-overlapping polls maintain separate `snapshotLastSeqRef` and `ballCursorRef` cursors, ignore stale/out-of-order snapshots, deduplicate deliveries by `${matchId}:${seq}`, and retain the last valid scoreboard with a `Reconnecting` banner on transient errors.
  - **Planned Phase 6 Migration:** `useLiveMatch` encapsulates transport behind a single hook interface so Phase 6 can replace REST polling with native `/ws?matchId=demo&since=<seq>` push delivery without rewriting dashboard components.

## Cricket Simulation Engine (Implemented in Phase 4)

### Simulator Lifecycle & Transaction Flow

```mermaid
flowchart TD
    Tick["Scheduler Tick (2000ms) or POST /api/matches/:id/simulate (ADMIN)"]
    Lock["SELECT ... FOR UPDATE on matches row"]
    Rules["CricketRulesEngine.applyDelivery()"]
    Seq["Allocate seq = last_seq + 1"]
    Persist["Insert balls row + update innings & matches"]
    Lifecycle{"Innings Completed?"}
    Inn2["Create Innings 2 (target = runs + 1)"]
    Cycle2["Complete MatchCycle + Start Cycle N+1 (keep last_seq)"]
    Event["Publish BallCommittedEvent (AFTER_COMMIT)"]

    Tick --> Lock --> Rules --> Seq --> Persist --> Lifecycle
    Lifecycle -- "Innings 1" --> Inn2 --> Event
    Lifecycle -- "Innings 2" --> Cycle2 --> Event
    Lifecycle -- "No" --> Event
```

- **Concurrency & Sequence Safety:** `MatchSimulationService` acquires a `PESSIMISTIC_WRITE` lock on `matches` (`findByIdForUpdate`) before reading `last_seq`, ensuring automatic scheduler ticks and concurrent `ADMIN` `POST /api/matches/:id/simulate` requests serialize cleanly without duplicate `seq` values or lost runs.
- **After-Commit Events:** `BallCommittedEvent` is published inside the transaction so future `@TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)` WebSocket broadcasters only emit committed deliveries.
- **REST Replay & Storage Growth:** `GET /api/matches/:id/balls?since=<seq>` uses `idx_balls_match_seq` (`match_id, seq ASC`) with `JOIN FETCH` for single-query replay across all cycles. At 1 delivery every 2 seconds (~1800/hour), a 1 KB row grows ~1.8 MB/hour (~43 MB/day), which PostgreSQL B-tree indexes handle comfortably; long-term archival can partition or archive completed cycles older than retention thresholds without touching active replay.

## Authentication, JWT & RBAC (Implemented in Phase 3)

### Authentication Request Flow

```mermaid
sequenceDiagram
    participant U as React Frontend
    participant C as AuthController
    participant S as AuthService
    participant DB as PostgreSQL (users)
    participant J as JwtTokenService (HS256)

    U->>C: POST /api/auth/signup or /login
    C->>S: Validate DTO + normalize email
    S->>DB: Lookup / insert user (BCrypt work factor 12)
    S->>J: Sign HS256 JWT (sub=userId, iss, iat, exp)
    J-->>C: Signed JWT
    C-->>U: 201/200 { token, user: { id, email, name, role } }
    U->>C: GET /api/auth/me (Authorization: Bearer token)
    C->>DB: NimbusJwtDecoder validates HS256/exp/iss + DatabaseJwtAuthenticationConverter loads current role
    C-->>U: 200 UserResponse
```

### Role Permission Matrix

| Endpoint / Route Pattern | Public | `FAN` | `ADMIN` |
| --- | --- | --- | --- |
| `GET /api/health` | Allow | Allow | Allow |
| `POST /api/auth/signup`, `POST /api/auth/login` | Allow | Allow | Allow |
| `GET /api/auth/me` | `401` | Allow | Allow |
| `GET /api/matches`, `/api/matches/*`, `/balls`, `/leaderboard` *(reserved)* | Allow | Allow | Allow |
| `POST /api/matches/*/predictions`, `/chat`, `/ask` *(reserved)* | `401` | Allow | Allow |
| `POST /api/matches/*/simulate` *(reserved)* | `401` | `403` | Allow |

### Security Decisions & Trade-offs

- **Stateless Bearer Auth & CSRF:** CSRF protection is disabled because authentication uses `Authorization: Bearer <token>` headers rather than browser-managed session cookies.
- **Database-Backed Role Verification:** `DatabaseJwtAuthenticationConverter` loads the user's current `UserRole` from PostgreSQL on every authenticated request rather than trusting a role claim in the JWT or frontend state.
- **BCrypt & 72-Byte Limit:** Passwords are hashed with `BCryptPasswordEncoder` (default work factor `12`) without trimming or mutating the raw password, and signup enforces BCrypt's 72 UTF-8 byte ceiling.
- **Frontend `sessionStorage` Trade-off:** Storing the short-lived JWT (60 min default) in `sessionStorage` scopes tokens to the current browser tab and clears them on tab close, trading cross-tab persistence and HttpOnly cookie XSS isolation for simplicity in this SPA demo.

## Database Schema & ER Diagram (Implemented in Phase 2)

Flyway migrations `V2__create_core_tables.sql` and `V3__seed_demo_match_data.sql` manage the 10-table PostgreSQL schema with Hibernate `ddl-auto: validate`.

```mermaid
erDiagram
    USERS ||--o{ PREDICTIONS : places
    USERS ||--o{ LEADERBOARD : ranks
    USERS ||--o{ CHAT_MESSAGES : sends
    TEAMS ||--o{ PLAYERS : rosters
    TEAMS ||--o{ MATCHES : plays_as
    MATCHES ||--o{ MATCH_CYCLES : runs
    MATCHES ||--o{ BALLS : records
    MATCHES ||--o{ PREDICTIONS : hosts
    MATCHES ||--o{ LEADERBOARD : tracks
    MATCHES ||--o{ CHAT_MESSAGES : hosts
    MATCH_CYCLES ||--o{ INNINGS : contains
    MATCH_CYCLES ||--o{ BALLS : groups
    MATCH_CYCLES ||--o{ PREDICTIONS : scopes
    INNINGS ||--o{ BALLS : logs
    INNINGS ||--o{ PREDICTIONS : targets

    USERS {
        uuid id PK
        string name
        string email "unique lower(email)"
        string password_hash
        string role "FAN | ADMIN"
        timestamptz created_at
        timestamptz updated_at
    }
    TEAMS {
        uuid id PK
        string name UK
        string short_name UK
    }
    PLAYERS {
        uuid id PK
        uuid team_id FK
        string name
        string playing_role "BATTER | BOWLER | ALL_ROUNDER | WICKET_KEEPER"
    }
    MATCHES {
        string id PK "e.g. demo"
        string title
        uuid team_a_id FK
        uuid team_b_id FK
        string status "SCHEDULED | LIVE | COMPLETED"
        int current_cycle
        bigint last_seq "monotonic across cycles"
        int overs_per_innings
    }
    MATCH_CYCLES {
        uuid id PK
        string match_id FK
        int cycle_number
        string status "LIVE | COMPLETED"
        uuid winner_team_id FK
    }
    INNINGS {
        uuid id PK
        uuid match_cycle_id FK
        int innings_number "1 | 2"
        uuid batting_team_id FK
        uuid bowling_team_id FK
        int total_runs
        int wickets "0..10"
        int legal_balls
        uuid striker_id FK
        uuid non_striker_id FK
        uuid current_bowler_id FK
        int target_runs
        string status "NOT_STARTED | IN_PROGRESS | COMPLETED"
    }
    BALLS {
        uuid id PK
        string match_id FK
        uuid match_cycle_id FK
        uuid innings_id FK
        bigint seq "unique (match_id, seq)"
        int over_number
        int delivery_number
        uuid batter_id FK
        uuid non_striker_id FK
        uuid bowler_id FK
        int batter_runs
        int extra_runs
        string extra_type "NONE | WIDE | NO_BALL | BYE | LEG_BYE"
        int total_runs
        boolean is_legal
        boolean is_wicket
        string wicket_type
        uuid dismissed_player_id FK
        int score_after
        int wickets_after
        int legal_balls_after
        text commentary
        string commentary_status "PENDING | READY | FAILED"
    }
    PREDICTIONS {
        uuid id PK
        uuid user_id FK
        string match_id FK
        uuid match_cycle_id FK
        uuid innings_id FK
        int over_number
        string bucket "0-5 | 6-10 | 11+"
        string status "PENDING | LOCKED | SCORED | VOID"
        int actual_runs
        int awarded_points "0 | 3 | 10"
    }
    LEADERBOARD {
        uuid id PK
        uuid user_id FK
        string match_id FK
        int total_points
        int predictions_count
        int correct_predictions
    }
    CHAT_MESSAGES {
        uuid id PK
        string match_id FK
        uuid user_id FK
        string text "max 500 chars"
        string moderation_status "PENDING | APPROVED | REJECTED"
    }
```

### Table Descriptions, Foreign Keys & Indexes

| Table | Primary Key | Key Foreign Keys | Key Constraints & Indexes |
| --- | --- | --- | --- |
| `users` | `id (UUID)` | — | `uq_users_email_lower` on `LOWER(email)`, `role IN ('FAN', 'ADMIN')` |
| `teams` | `id (UUID)` | — | Unique `name`, unique `short_name` |
| `players` | `id (UUID)` | `team_id -> teams(id)` | `idx_players_team_id`, valid `playing_role` |
| `matches` | `id (VARCHAR)` | `team_a_id`, `team_b_id -> teams(id)` | `team_a_id <> team_b_id`, `last_seq >= 0`, `overs_per_innings` 1..50 |
| `match_cycles` | `id (UUID)` | `match_id -> matches(id)`, `winner_team_id -> teams(id)` | `uq_match_cycles_match_cycle (match_id, cycle_number)`, `idx_match_cycles_match_id` |
| `innings` | `id (UUID)` | `match_cycle_id`, `batting_team_id`, `bowling_team_id`, `striker_id`, `non_striker_id`, `current_bowler_id` | `uq_innings_cycle_number (match_cycle_id, innings_number)`, `wickets` 0..10, `legal_balls >= 0`, `batting_team_id <> bowling_team_id` |
| `balls` | `id (UUID)` | `match_id`, `match_cycle_id`, `innings_id`, `batter_id`, `non_striker_id`, `bowler_id`, `dismissed_player_id` | `uq_balls_match_seq (match_id, seq)`, `idx_balls_match_seq (match_id, seq ASC)`, `idx_balls_innings_over (innings_id, over_number, seq ASC)` |
| `predictions` | `id (UUID)` | `user_id`, `match_id`, `match_cycle_id`, `innings_id` | `uq_predictions_user_innings_over (user_id, innings_id, over_number)`, `bucket IN ('0-5','6-10','11+')`, `awarded_points IN (0,3,10)`, `idx_predictions_innings_over_status` |
| `leaderboard` | `id (UUID)` | `user_id`, `match_id` | `uq_leaderboard_match_user (match_id, user_id)`, `idx_leaderboard_match_ranking (match_id, total_points DESC, correct_predictions DESC, updated_at ASC)` |
| `chat_messages` | `id (UUID)` | `match_id`, `user_id` | `idx_chat_messages_match_history (match_id, moderation_status, created_at DESC)`, `text` non-blank <= 500 chars |

### Match Cycle Lifecycle & Ball Sequence Strategy

- **Continuous Demo Match (`demo`):** When a 10-over-per-side match cycle finishes, a new `match_cycles` row (`cycle_number + 1`) and fresh `innings` rows are created while `matches.last_seq` continues incrementing monotonically (`last_seq + 1`). `last_seq` is **never** reset between cycles, ensuring WebSocket clients reconnecting with `since=<seq>` never suffer sequence collisions.
- **Atomic Sequence Allocation (Planned Phase 3+):** The simulator will lock the `matches` row (`SELECT ... FOR UPDATE`), increment `last_seq`, insert the `balls` row, and update `innings` (`total_runs`, `wickets`, `legal_balls`) in a **single database transaction**. Any failure rolls back the entire transaction so no gaps are left in `seq`.
- **Overs & Run Rate:** Derived strictly from integer `legal_balls` (`(legal_balls / 6) + "." + (legal_balls % 6)`), never stored as floating-point values. Wides and no-balls set `is_legal = false` and do not increment `legal_balls`.

### Transaction Boundaries, Prediction Locking & Scoring Policy (Planned Phase 3+)

- **Prediction Uniqueness:** Enforced at the database level via `uq_predictions_user_innings_over (user_id, innings_id, over_number)` to prevent duplicate submissions under concurrent HTTP requests.
- **Locking:** Before persisting the first delivery of over $N$, all `PENDING` predictions for `(innings_id, over_number = N)` transition to `LOCKED` with `locked_at = NOW()` in the same transaction.
- **Scoring & Leaderboard:** When the 6th legal ball of over $N$ completes, `LOCKED` predictions for over $N$ are scored exactly once (`status = 'SCORED'`, `awarded_points` in `{0, 3, 10}`) and `leaderboard` totals (`total_points`, `predictions_count`, `correct_predictions`) are updated in the **same transaction**. Leaderboard points are cumulative per `match_id` across `demo` cycles.
- **Incomplete Overs Policy:** If an innings ends early (all out or target chased) before 6 legal deliveries are bowled in over $N$, any `LOCKED` or `PENDING` predictions for that incomplete over are marked `VOID` (0 points, not counted against accuracy).

### Database Design Trade-offs

- **Flyway `11.20.3`:** Upgraded from Spring Boot 3.5.16's default `11.7.2` to eliminate the PostgreSQL 18.6 unsupported-database warning while staying on the same Flyway 11.x major release.
- **No Bidirectional JPA Collections:** Entities use unidirectional `@ManyToOne(fetch = FetchType.LAZY)` relationships to prevent N+1 queries and accidental recursive JSON serialization; all list queries accept `Pageable` to avoid unbounded reads.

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

## Phase 9: AI Ball Commentary & Grounded Ask the Match

### Asynchronous Commentary Pipeline & Quota Management
- **Non-blocking After-Commit Flow:** `MatchSimulationService` commits the ball as `commentary_status = 'PENDING'` and publishes `BallCommittedEvent`. `BallBroadcastListener` immediately pushes `type: "ball"` over WebSocket, while `CommentaryWorker` asynchronously batches pending balls (`AI_COMMENTARY_BATCH_SIZE=10`, `AI_COMMENTARY_MAX_WAIT_MS=15000`, `AI_COMMENTARY_MAX_CONCURRENT_REQUESTS=2`).
- **Atomic Claiming & Recovery:** `V5__ai_commentary_fields.sql` adds `commentary_attempts`, `commentary_claimed_at`, `commentary_updated_at`, and partial index `idx_balls_commentary_pending`. `CommentaryService.claimNextPendingBatch` atomically sets `commentary_claimed_at` with a 30s lease, releases the DB transaction before calling Gemini, validates every returned `seq` + `CommentaryValidator` rules (no invented numbers, no unrelated players, no speculative fielding/weather/speed terms), and persists `READY` or increments attempts up to `maxAttempts=3` (`FAILED`).
- **WebSocket Update (`type: "commentary"`):** Committed commentary publishes `CommentaryUpdatedEvent` (`{"type":"commentary","matchId":"demo","ballSeq":125,"commentary":"...","status":"READY"}`), sent via `MatchWebSocketHub.notifyCommentaryUpdatedAsync` without touching `lastContiguousSeq` or duplicating `type: "ball"`.
- **Quota Note:** At 30 balls/min (~43,200/day), batching 10 balls/request reduces Gemini traffic to ~3 RPM (~4,320 RPD). Continuous 24/7 operation still requires a Gemini tier/quota supporting ~4,320 RPD plus interactive chat/Ask requests.

### Grounded Ask the Match (`POST /api/matches/:id/ask`)
- **Two-Stage Anti-Hallucination Pipeline:**
  1. **Intent Extraction:** `AskService` wraps `<UNTRUSTED_QUESTION>` and asks `gemini-3.5-flash-lite` for structured JSON `{intent, scope, player}` constrained to the allowlisted `AskIntent` and `AskScope` enums (with prompt-injection filtering and a safe deterministic fallback if Gemini is unavailable).
  2. **Consistent Snapshot & Deterministic Rendering:** `AskSnapshotLoader` opens a `@Transactional(readOnly = true)` snapshot at a single `asOfSeq` and `cycleNumber`, computes exact batting/bowling/chase/over metrics in Java (`CricketRulesEngine`), and renders the answer strictly from stored numbers—zero LLM-generated numbers can enter the response. Unsupported questions return HTTP `200` with `grounded: false` and `"I don't have enough stored match data to answer that question."`.
- **Rate Limiting:** `AskRateLimiter` enforces `5` questions per `60` seconds per authenticated user (`429` + `Retry-After`), separate from `ChatRateLimiter` (single-instance in-memory; Redis-backed in multi-instance deployments).

### Phase 9 Verification Summary (`gemini-3.5-flash-lite` & 50-Client Benchmark)
- **50-Client WebSocket Regression (with active simulator + AI commentary worker):** `50/50` connected, `500/500` expected ball receipts (`maxSeq=10`), `0` missing, `0` duplicates, `0` out-of-order, `p50=18ms`, `p95=330ms`, `p99=378ms`, `max=391ms` (all `< 1000ms`), `9/10` balls `READY` (`1` pending in-flight, `0` failed), `9` `type: "commentary"` broadcasts.

## Phase 10: UI/UX Enhancement & Accessibility

- **Broadcast Design System & Landmarks:** Preserved the deep-navy (`#060b16` / `#0b1324`) and high-contrast teal (`#2dd4bf`) dark theme with `tabular-nums` alignment, `prefers-reduced-motion` support, a keyboard-accessible "Skip to main content" link (`#main-content`), and explicit `Simulated Demo` labelling in `MatchHeader`.
- **Match Section Navigation & Chase Progress:** Added `MatchSectionNav` (`#scorecard`, `#commentary`, `#predictions`, `#leaderboard`, `#fan-chat`, `#ask-match`) with `scroll-mt-24` offsets so sticky navigation never obscures anchored sections, plus an ARIA `progressbar` in `LiveScoreboard` during second-innings chases.
- **Ask the Match Live Verification:** Verified `Who has taken the most wickets?`, `What is the current run rate?`, `How many runs are required?`, `Who won the previous match?`, and unsupported weather refusal (`grounded: false`) against live `demo` match state, alongside a 50-client WebSocket load run (`450/450` receipts, `0` missing/duplicates/out-of-order, `p50=18ms`, `p95=53ms`, `max=54ms`).

## Phase 11: Distributed Redis Scaling, AI Innings Summaries, PWA & Voice

### Redis Pub/Sub Topology & Failure Recovery
- **Environment-Controlled Activation:** `REDIS_ENABLED=false` preserves single-instance mode cleanly; `REDIS_ENABLED=true` activates `RedisConfig` (`LettuceConnectionFactory` parsing `REDIS_URL` with `redis://`, `rediss://` TLS, and auth), `RedisMatchPublisher`, `RedisMatchSubscriber`, and `RedisSimulatorLeaderService`.
- **After-Commit Fan-out & Ordering:** `BallBroadcastListener` dispatches locally on the origin instance after PostgreSQL commit and publishes `RedisEventEnvelope` (`BALL`, `COMMENTARY`, `CHAT`, `LEADERBOARD`, `INNINGS_SUMMARY`) to `krikbuzz:match:<id>`. Peer instances dispatch via `MatchWebSocketHub`'s per-match `contiguousBroadcastSeq` sequencer, which deduplicates and fetches any missing `seq` from PostgreSQL.
- **Redis Outage & Reconnect Reconciliation:** `RedisHealthTracker` tracks Pub/Sub health honestly. During a Redis outage, origin instances fall back to local WebSocket dispatch and local sliding-window rate limiting without blocking the simulator. `RedisMatchSubscriber` pings Redis every 3s and triggers `MatchWebSocketHub.reconcileActiveChannelsFromDatabase()` upon recovery to replay missed balls from PostgreSQL.
- **Simulator Coordination & Distributed Rate Limiting:** `MatchSimulationScheduler` supports dedicated `SIMULATOR_ENABLED=false` on peer nodes plus a Redis `SET NX PX` leader lease (`RedisSimulatorLeaderService`) backed by PostgreSQL's `SELECT ... FOR UPDATE` match-row lock. `ChatRateLimiter` and `AskRateLimiter` execute an atomic Redis Lua sliding-window script (`ZREMRANGEBYSCORE` + `ZCARD` + `ZADD` + `PEXPIRE`) across instances.

### AI Innings Summaries (G2), PWA & Voice Ask
- **Innings Summaries (`V6` `innings_summaries`):** `MatchLifecycleService` publishes `InningsCompletedEvent`; `InningsSummaryService` asynchronously generates 3 grounded highlights via `gemini-3.5-flash-lite`, validates all numbers/player names against stored facts, falls back to deterministic `FALLBACK` highlights on failure/rejection, persists idempotently (`uq_innings_summaries_innings`), and broadcasts `type: "innings_summary"` over WebSocket & Redis Pub/Sub.
- **PWA & Offline Scorecard:** `manifest.webmanifest`, SVG app icons, and `sw.js` cache static assets and only the public `GET /api/matches/demo` scorecard (never auth, chat, predictions, or Ask). `useLiveMatch` caches the public scorecard in `localStorage` and displays `OFFLINE — Cached scorecard (not live)` with `Last updated` timestamp when offline, reconnecting with `since=<lastContiguousSeq>` when online.
- **Voice Ask:** `AskMatchPanel` enables an optional `SpeechRecognition` microphone button only when supported, requesting permission on click and populating the input field before user submission.

### Scaling Limitations at 100,000 Concurrent Fans
- **WebSocket Connections & OS Limits:** 100k concurrent WebSockets exceed single-JVM socket/thread/heap capacity (~10k–25k per tuned node), requiring 5–10+ backend nodes behind an L7 WebSocket-aware load balancer (sticky/round-robin with `since=<seq>` reconnect).
- **PostgreSQL Replay & Connection Pool:** Reconnect storms (e.g., 100k clients replaying simultaneously) would saturate a single PostgreSQL primary; production at 100k scale needs PgBouncer, read replicas for `GET /balls` replay, and Redis-cached recent ball windows.
- **Redis Pub/Sub:** Single-node Redis Pub/Sub fans out every message to all subscribed backend nodes; at high match/chat volume, sharded Pub/Sub (Redis 7+ `SPUBLISH`/`SSUBSCRIBE`) or Kafka/NATS is needed.

## Phase 12: Production Readiness & Test Report

- Full verification matrix, security audit findings, load-test latencies, AI quota measurements, and headless Chrome responsive/offline results are documented in [docs/TEST_REPORT.md](docs/TEST_REPORT.md).
