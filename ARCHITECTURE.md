# Architecture — Krikbuzz Live

Krikbuzz Live is a real-time cricket match centre engineered around **strict delivery ordering**, **zero-miss reconnect replay**, **server-enforced RBAC**, and **database-grounded AI**.

---

## 1. High-Level System Diagram

```mermaid
flowchart LR
    subgraph Client["Web Client (Vercel · React 19 + PWA)"]
        UI["Pavilion Editorial UI\nScoreboard · Feed · Predict · Chat · Ask"]
        SW["Service Worker + Offline Snapshot"]
    end

    subgraph Backend["Spring Boot 3.4 Backend (Render · Java 21)"]
        SEC["SecurityFilterChain\nJWT (Bearer + HttpOnly Cookie)"]
        API["REST Controllers\nAuth · Match · Prediction · Chat · Ask"]
        SIM["BallSimulatorService\n(@Scheduled 3s, demo loop)"]
        SCORE["CricketScoringService\n(@Transactional + Pessimistic Lock)"]
        HUB["LiveBallHub\nNative WebSocket /ws"]
        ASYNC["@Async Post-Commit Listeners\nBallCommentary · InningsSummary"]
        AI["GeminiClient + Guardrails\n(Deterministic Grounded Fallbacks)"]
    end

    DB[("PostgreSQL 16\nFlyway V1–V4")]
    GEMINI["Google Gemini API\n(gemini-2.5-flash)"]

    UI -->|"HTTPS REST (/api/*)"| SEC --> API
    UI <-->|"WSS (/ws?matchId&since)"| HUB
    SW -.->|"Offline shell & last score"| UI

    SIM --> SCORE
    API --> SCORE
    API --> DB
    SCORE -->|"persist + lock"| DB
    SCORE -->|"AFTER_COMMIT events"| HUB
    SCORE -->|"AFTER_COMMIT events"| ASYNC
    ASYNC --> AI
    API --> AI
    AI -->|"x-goog-api-key"| GEMINI
    ASYNC -->|"persist commentary/summary"| DB
    ASYNC -->|"broadcast typed events"| HUB
```

---

## 2. Data Model (PostgreSQL + Flyway V1–V4)

```mermaid
erDiagram
    USERS {
        uuid id PK
        varchar name
        varchar email UK
        varchar password_hash
        varchar role "FAN | ADMIN"
        timestamptz created_at
    }

    MATCHES {
        varchar id PK "e.g. demo"
        varchar name
        varchar status "UPCOMING | LIVE | COMPLETED"
        int cycle "Increments when demo loops"
        int current_innings "1 | 2"
        int total_runs
        int total_wickets
        int legal_balls
        int first_innings_runs "nullable"
        int first_innings_wickets "nullable"
        timestamptz created_at
    }

    BALLS {
        uuid id PK
        varchar match_id FK
        int seq "UK (match_id, seq)"
        int cycle
        int innings "1 | 2"
        int over_number
        int ball_number
        int runs
        int extras
        varchar extra_type "NONE|WIDE|NO_BALL|BYE|LEG_BYE"
        boolean wicket
        varchar dismissal_type "nullable"
        varchar batter_name "nullable"
        varchar bowler_name "nullable"
        varchar commentary "nullable"
        varchar commentary_source "AI | FALLBACK"
        timestamptz created_at
    }

    PREDICTIONS {
        uuid id PK
        varchar match_id FK
        uuid user_id FK
        int cycle
        int innings "1 | 2"
        int over_number "1..20"
        varchar bucket "ZERO_TO_FIVE|SIX_TO_TEN|ELEVEN_PLUS"
        int points "0 | 3 | 10"
        varchar status "PENDING | SCORED | LOCKED"
        timestamptz created_at
    }

    CHAT_MESSAGES {
        uuid id PK
        varchar match_id FK
        uuid user_id FK
        varchar text "max 500"
        varchar moderation_status "APPROVED | BLOCKED"
        timestamptz created_at
    }

    INNINGS_SUMMARIES {
        uuid id PK
        varchar match_id FK
        int cycle
        int innings "1 | 2"
        int total_runs
        int total_wickets
        int legal_balls
        varchar highlight_1
        varchar highlight_2
        varchar highlight_3
        varchar source "AI | FALLBACK"
        timestamptz created_at
    }

    MATCHES ||--o{ BALLS : "records"
    MATCHES ||--o{ PREDICTIONS : "scopes"
    MATCHES ||--o{ CHAT_MESSAGES : "hosts"
    MATCHES ||--o{ INNINGS_SUMMARIES : "summarizes"
    USERS ||--o{ PREDICTIONS : "submits"
    USERS ||--o{ CHAT_MESSAGES : "sends"
```

### Key Constraints & Indexes
- `uk_balls_match_seq` on `(match_id, seq)` enforces strict monotonic delivery order.
- `uk_predictions_match_cycle_user_over` on `(match_id, cycle, user_id, innings, over_number)` prevents double predictions while allowing the `demo` match to loop indefinitely across cycles.
- `uk_innings_summary_unique` on `(match_id, cycle, innings)` guarantees one summary per completed innings.
- `idx_balls_match_cycle_innings_over` supports fast over-locking, prediction scoring, and scorecard aggregation.

---

## 3. Core Flows

### A. Zero-Miss WebSocket Reconnect & Replay

```mermaid
sequenceDiagram
    participant C as Web Client
    participant H as LiveBallHub
    participant DB as PostgreSQL
    participant S as CricketScoringService

    Note over C: Network drops at seq = 42
    S->>DB: Lock match row, insert seq 43 & 44, commit
    S-->>H: BallRecordedEvent (AFTER_COMMIT)
    C->>H: Connect /ws?matchId=demo&since=42
    rect rgb(235, 243, 238)
        Note over H: synchronized (replayLock)
        H->>DB: Query max seq (replayThrough = 44)
        H->>H: Register session with lastSequence = min(42, 44)
        H->>DB: Fetch balls in (42, 44] ASC
        H-->>C: Replay seq 43 (type: "ball")
        H-->>C: Replay seq 44 (type: "ball")
        H->>H: Advance lastSequence = 44
    end
    S->>DB: Insert seq 45, commit
    S-->>H: BallRecordedEvent (AFTER_COMMIT)
    H->>H: Check 45 > lastSequence (44)
    H-->>C: Live seq 45 (type: "ball")
```

**Why this never misses or duplicates a ball:**
1. The client's `replayThrough` snapshot and session registration happen inside `replayLock`.
2. Events publish only `AFTER_COMMIT`, so clients never see rolled-back deliveries.
3. `sendBall` skips any event with `seq <= subscription.lastSequence()`.
4. Clients also keep an HTTP replay fallback (`GET /api/matches/:id/balls?since=<seq>`).

### B. Grounded AI Pipeline (Never Blocking Live Scoring)

- **Commentary (`BallCommentaryService`)**: Runs `@Async` after DB commit using only persisted delivery fields (`overNumber`, `ballNumber`, `batterName`, `bowlerName`, `runs`, `extras`, `extraType`, `wicket`, `dismissalType`). Updates `balls.commentary` and broadcasts `{ "type": "commentary", "seq": ..., "commentary": ... }`. Uses a 60s circuit-breaker cooldown on provider errors and writes a strictly factual fallback line so every ball always has commentary.
- **Ask the Match (`AskMatchService`)**:
  1. Refuses unsupported external topics (weather, stadium, toss, future odds) before calling Gemini.
  2. Aggregates authoritative stats from PostgreSQL via `MatchStatsCalculator` (score, wickets, overs, CRR, fours, sixes, extras, per-batter & per-bowler stats, last 12 balls).
  3. Sends a strict system prompt treating both match data and the user's question as untrusted content.
  4. **Numeric grounding verifier** (`containsOnlyGroundedNumbers`): rejects any answer containing a number absent from the supplied snapshot.
  5. Falls back deterministically to DB-computed answer templates when Gemini is unavailable or unconfigured.
- **Moderation (`ChatModerationService`)**: Runs a fast local keyword blocklist first, then calls Gemini for nuanced moderation verdicts (`APPROVED` / `BLOCKED`). Provider errors degrade safely to the local filter instead of causing HTTP 502 outages; blocked messages return **HTTP 422**.
- **Innings Summaries (`InningsSummaryService`)**: Fires `@Async` after commit on innings end, generating 3 factual highlights (Gemini or deterministic fallback), persisted to `innings_summaries` and broadcast via `{ "type": "innings_summary" }`.

---

## 4. Key Trade-Offs

| Decision | Trade-Off Chosen | Why |
| --- | --- | --- |
| **Native WebSockets vs Socket.IO/STOMP** | Native Spring `TextWebSocketHandler` at `/ws` | Directly matches the required contract, zero framing overhead, minimal bundle size. |
| **In-process `LiveBallHub` vs Redis Pub/Sub** | Single-node hub with clean event boundaries | Simple, fast, zero extra infra cost for single-instance Render/Docker deployment; documented path to Redis Pub/Sub below. |
| **Pessimistic row lock on `matches`** | `SELECT ... FOR UPDATE` per delivery | Guarantees gap-free, strictly increasing `seq` per match under concurrent admin/simulator writes. Acceptable because write throughput is ~1 ball / 3s per match. |
| **Dual Auth (HttpOnly Cookie + In-memory Bearer)** | Cookie for same-site refresh + in-memory JWT header | Satisfies Bearer API contract **and** works in strict Incognito / third-party-cookie-blocking browsers without storing JWTs in `localStorage`. |
| **Gemini 2.5 `thinkingBudget: 0`** | Disable internal reasoning tokens | Prevents tiny output caps (`16–80` tokens) from returning empty text and keeps latency low for live chat and commentary. |
| **Looping `demo` match `cycle` column** | Cycle counter on `matches`, `balls`, `predictions` | Lets `demo` run forever without colliding with earlier loops' over locks or prediction unique constraints, while non-`demo` matches transition to `COMPLETED`. |

---

## 5. What Breaks First at 100,000 Concurrent Fans

1. **In-process `LiveBallHub` fan-out & memory**: Synchronized iteration over 100k open sockets on one JVM hits thread/memory/tail-latency limits first.
   - *Fix:* Run multiple stateless WebSocket gateway nodes behind an L7 load balancer using **Redis Pub/Sub** (or Kafka/NATS) to broadcast committed events across nodes, with non-blocking async send buffers.
2. **PostgreSQL reconnect storms**: If 50k mobile fans reconnect simultaneously after a network dip, running per-socket `findByMatchIdAndSeqGreaterThan` queries will exhaust DB connections.
   - *Fix:* Serve hot replay windows (last ~200 balls) from a **Redis ring buffer / sorted set**, add read replicas, and use jittered exponential backoff on the client.
3. **In-memory chat rate limiting & AI quota**: Process-local rate limit maps don't share state across instances, and calling Gemini synchronously per chat message risks 429s under burst load.
   - *Fix:* Move sliding-window rate limits to Redis Lua scripts, put a bounded `@Async` executor in front of AI tasks, and cache moderation/commentary results.
4. **On-the-fly scorecard aggregation**: Re-scanning all balls in an innings on every `/scorecard` poll scales linearly with match length.
   - *Fix:* Cache the latest scorecard snapshot keyed by `(matchId, latestSeq)` in Redis or maintain materialized per-batter/bowler rollup tables.
