# Krikbuzz Live

Krikbuzz Live is a mobile-first, real-time cricket match centre built with **React 19 + TypeScript + Tailwind v4**, **Spring Boot 3.4 (Java 21)**, **PostgreSQL + Flyway**, native **WebSockets**, and **Google Gemini AI**.

Designed with a **Pavilion Editorial** aesthetic (warm paper canvas, deep pitch-green masthead, leather-ball crimson & brass trophy accents, condensed tabular scoreboard numerals, and a sticky mobile bottom dock).

The `demo` match (`India vs Australia`) is auto-created at startup and driven forever by the server ball simulator (one delivery every 3 seconds, looping across cycles so overs and predictions never collide).

---

## Run with Docker Compose

1. Copy `.env.example` to `.env` and replace the development JWT and database secrets.
2. Start the full stack:

   ```powershell
   docker compose up --build
   ```

3. Open `http://localhost:3000` (or `FRONTEND_PORT`). Nginx proxies `/api/` and `/ws` to the backend. PostgreSQL data persists in `postgres_data`.

Set `GEMINI_API_KEY` in `.env` to enable Gemini-powered commentary, innings summaries, moderation, and Ask the Match. Without a key (or during provider outages), the app stays live with deterministic grounded commentary/summaries, grounded stat fallback answers, and local chat moderation rules.

---

## API & WebSocket Contract

| Method / Protocol | Endpoint | Auth | Notes |
| --- | --- | --- | --- |
| `GET` | `/api/health` | Public | `{ "status": "ok" }` |
| `POST` | `/api/auth/signup` | Public | `{ email, password, name }` → `{ token, user }` (always `FAN`) + HttpOnly cookie |
| `POST` | `/api/auth/login` | Public | `{ email, password }` → `{ token, user }` + HttpOnly cookie |
| `POST` | `/api/auth/logout` | Public | Clears auth cookie |
| `GET` | `/api/auth/me` | Auth | Current user profile |
| `GET` | `/api/matches` | Public | Enriched live match summaries |
| `GET` | `/api/matches/:id` | Public | Single match summary (includes `cycle`, `currentOverStarted`, `currentBatter`, `currentBowler`, target) |
| `GET` | `/api/matches/:id/balls?since=<seq>` | Public | `{ "balls": [...] }` strictly after `seq` in ascending order |
| `GET` | `/api/matches/:id/scorecard` | Public | Batting & bowling aggregates + extras breakdown |
| `GET` | `/api/matches/:id/summaries` | Public | Completed innings 3-highlight summaries (`AI` or `FALLBACK`) |
| `POST` | `/api/matches/:id/predictions` | Auth | `{ innings, over, bucket: "0-5" \| "6-10" \| "11+" }`; locked once over begins; one per user per over per cycle |
| `GET` | `/api/matches/:id/predictions` | Auth | Current fan's prediction tickets & points for the active cycle |
| `GET` | `/api/matches/:id/leaderboard` | Public | Exact hit = `10` pts, adjacent bucket = `3` pts |
| `GET` | `/api/matches/:id/chat` | Auth | Recent 50 approved messages |
| `POST` | `/api/matches/:id/chat` | Auth | `{ text }`; 5 msgs / 10s / user / match (`429`); moderation block (`422`) |
| `POST` | `/api/matches/:id/ask` | Auth | `{ question }` → `{ answer }` strictly grounded in DB stats |
| `POST` | `/api/matches/:id/simulate` | `ADMIN` | Records one simulated delivery |
| `WS` | `/ws?matchId=<id>&since=<seq>` | Public | JSON events: `type: "ball"` (monotonic `seq`), `"commentary"`, `"chat"`, `"innings_summary"` |

---

## Walkthrough Guide

### 1. How a reconnecting fan gets missed balls
- Every ball is persisted in PostgreSQL with a per-match monotonically increasing `seq` enforced by `uk_balls_match_seq` and a pessimistic row lock (`findByIdForUpdate`) on the match.
- On connect, `LiveBallHub` acquires `replayLock`, reads the current committed max sequence (`replayThrough`), registers the session at `min(since, replayThrough)`, and replays `(replayAfter, replayThrough]` in ascending order **before** any live broadcast can run.
- Live events use `@TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)`, so uncommitted deliveries never leak, and `sendBall` skips any `ball.seq() <= subscription.lastSequence()`, preventing duplicate delivery during replay/live overlap.

### 2. How we stop the AI from inventing stats
- `BallCommentaryService` runs `@Async` after commit using only persisted ball data (`batterName`, `bowlerName`, runs, extras, wicket, dismissal) — never blocking the live WebSocket feed.
- `AskMatchService` computes exact match aggregates from persisted `balls` in PostgreSQL via `MatchStatsCalculator` (score, wickets, overs, run rate, fours, sixes, extras, per-batter & per-bowler stats, recent 12 balls).
- System instructions treat both match data and user questions as untrusted data. Unsupported external topics (weather, toss, stadium, future predictions) are refused before calling Gemini.
- Every numeric token in Gemini's answer is regex-checked against numbers present verbatim in the supplied match snapshot (`containsOnlyGroundedNumbers`). Any ungrounded number triggers a clean refusal.
- If `GEMINI_API_KEY` is absent or unavailable, deterministic grounded templates answer core stat questions (top scorer, most wickets, run rate, boundaries, extras, score) strictly from DB data.

### 3. What breaks first at 100,000 fans (and how to scale)
1. **Single-node in-process `LiveBallHub`**: Holding 100k WebSocket sessions and looping synchronously inside `synchronized (replayLock)` hits JVM memory, file descriptor, and tail-latency limits first. **Fix:** Run multiple stateless WS gateway nodes behind an L7 load balancer and fan out committed ball/chat/summary events through **Redis Pub/Sub** (or Kafka/NATS).
2. **PostgreSQL read amplification on reconnect storms**: If 50k fans reconnect simultaneously after a stadium dip, per-socket `findByMatchIdAndSeqGreaterThan...` queries will saturate DB connections. **Fix:** Serve hot replay windows `(seq - 200 .. seq)` from Redis sorted sets / ring buffers, add read replicas, and apply jittered exponential backoff on the client.
3. **In-memory chat rate limiter & AI provider quotas**: `ChatService` stores rate-limit windows in process memory and calls Gemini synchronously per chat message. **Fix:** Move rate limits to Redis sliding-window Lua scripts and batch/cache moderation & commentary (with a bounded async executor + circuit breaker).
4. **Synchronous `MatchController` scorecard aggregation**: Scanning all deliveries of an innings on every HTTP poll doesn't scale linearly. **Fix:** Maintain materialized batter/bowler rollups or cache the latest scorecard snapshot in Redis keyed by `(matchId, latestSeq)`.

---

## Bonus Features Included
- **Offline PWA Scorecard**: `manifest.webmanifest`, stitched leather-ball `icon.svg`, service worker (`public/sw.js`) app-shell caching, and automatic caching of the last public scoreboard snapshot (never stores JWT).
- **Wicket Push Notifications**: Browser Notification API toggle + in-app crimson wicket banner on live dismissals (suppressed during initial replay).
- **Voice "Ask the Match"**: Web Speech API microphone button inside Ask the Match with live listening state and quick-question pills.
- **AI Innings Summaries (G2)**: Asynchronous 3-highlight innings reports persisted in `innings_summaries`, broadcast over WebSocket, and retrievable via `GET /api/matches/:id/summaries`.

---

## Project Checks

```powershell
mvn -f backend\pom.xml test
npm --prefix frontend run build
```

Backend tests use H2 in PostgreSQL compatibility mode with full Flyway migrations (`V1`–`V4`).
