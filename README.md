# Krikbuzz Live

A mobile-first, real-time cricket match centre with **sequence-guaranteed WebSocket replay**, **over predictions & leaderboard**, **rate-limited moderated fan chat**, and **database-grounded AI commentary, innings summaries & Q&A**.

Designed with a **Pavilion Editorial** aesthetic (warm daylight broadsheet canvas, deep pitch-green masthead, leather-ball crimson & brass accents, tabular condensed numerals, and a sticky mobile bottom dock).

---

## Live Deployment

| Service | URL |
| --- | --- |
| **Frontend (Vercel)** | https://krikbuzz-live-soumen13.vercel.app/ |
| **Backend API & WS (Render)** | https://krikbuzz-live-backend-7fst.onrender.com |
| **Health Check** | https://krikbuzz-live-backend-7fst.onrender.com/api/health |
| **Live WebSocket** | `wss://krikbuzz-live-backend-7fst.onrender.com/ws?matchId=demo&since=0` |

> Note: Render free tier services may take ~30–60s to wake on the first cold request. Once warm, the `demo` match (`India vs Australia`) records one ball every 3 seconds, looping forever across match cycles.

See [ARCHITECTURE.md](ARCHITECTURE.md) for system diagrams, ER schema, reconnect replay flow, trade-offs, and the 100k-fan scaling plan.

---

## Tech Stack

- **Frontend:** React 19, TypeScript, Vite 6, Tailwind CSS v4, React Router 7, Lucide Icons, PWA Service Worker
- **Backend:** Java 21, Spring Boot 3.4.5, Spring Security (JJWT HS256), Spring Data JPA, Native WebSockets
- **Database:** PostgreSQL 16 with Flyway migrations (`V1`–`V4`) — H2 PostgreSQL mode for tests
- **AI:** Google Gemini REST API (`gemini-2.5-flash`) with strict grounding & deterministic fallbacks
- **Infra:** Docker Compose, Nginx reverse proxy, Vercel (frontend), Render (backend + Postgres)

---

## Test Logins & Roles

- **Public Fan Account:** Sign up directly on `/signup` with any email and password (8+ chars). Public registration **always** assigns `FAN` (server-enforced; passing `"role": "ADMIN"` is ignored).
- **Admin Account (for `POST /api/matches/:id/simulate`):** No hardcoded credentials are stored in the repository. Configure via environment variables on startup:
  - `ADMIN_BOOTSTRAP_NAME`
  - `ADMIN_BOOTSTRAP_EMAIL`
  - `ADMIN_BOOTSTRAP_PASSWORD` (min 8 chars)
- **Local Dev Example:** Set your own values in `.env` (copied from `.env.example`), never commit `.env`.

---

## Local Setup

### Option A — Docker Compose (Recommended)
1. Copy `.env.example` to `.env` and replace the placeholder DB and JWT secrets (minimum 32 chars for `JWT_SECRET`).
2. Start PostgreSQL, Spring Boot backend, and Nginx frontend:
   ```powershell
   docker compose up --build
   ```
3. Open `http://localhost:3000`. Nginx proxies `/api/` and `/ws` to the backend.
4. Stop with `docker compose down` (add `-v` to wipe the Postgres volume).

### Option B — Manual Dev Run
- **Backend** (requires PostgreSQL running + `.env` variables exported):
  ```powershell
  mvn -f backend\pom.xml spring-boot:run
  ```
- **Frontend:**
  ```powershell
  npm --prefix frontend install
  npm --prefix frontend run dev
  ```
- **Run Project Checks:**
  ```powershell
  mvn -B -f backend\pom.xml test
  npm --prefix frontend run build
  ```

---

## Environment Variables (`.env.example`)

See [.env.example](.env.example) for the full template:
- Database: `POSTGRES_DB`, `POSTGRES_USER`, `POSTGRES_PASSWORD`, `DATABASE_URL`, `DATABASE_USERNAME`, `DATABASE_PASSWORD`
- Security: `JWT_SECRET` (≥32 bytes), `JWT_EXPIRATION_MS`, `COOKIE_NAME`, `COOKIE_SECURE`, `COOKIE_SAME_SITE`, `ALLOWED_ORIGINS`
- Admin bootstrap: `ADMIN_BOOTSTRAP_NAME`, `ADMIN_BOOTSTRAP_EMAIL`, `ADMIN_BOOTSTRAP_PASSWORD`
- AI: `GEMINI_API_KEY` (optional — enables live Gemini calls; safe grounded fallbacks stay active without it), `GEMINI_MODEL` (default `gemini-2.5-flash`)
- Frontend: `VITE_API_BASE_URL`, `VITE_WS_BASE_URL` (leave empty for local proxy)

For cross-origin production deployments (Vercel + Render), set:
- Render: `COOKIE_SECURE=true`, `COOKIE_SAME_SITE=None`, `ALLOWED_ORIGINS=https://krikbuzz-live-soumen13.vercel.app`
- Vercel: `VITE_API_BASE_URL=https://krikbuzz-live-backend-7fst.onrender.com`, `VITE_WS_BASE_URL=wss://krikbuzz-live-backend-7fst.onrender.com`

---

## Feature Status

| Requirement | Status | Implementation |
| --- | --- | --- |
| **M1** Auth & roles (`FAN` / `ADMIN`) | ✅ Done | BCrypt + JWT (Bearer & HttpOnly cookie + in-memory header for strict Incognito), server-enforced `@PreAuthorize` / `SecurityFilterChain`. |
| **M2** Sequenced live feed & scorecard | ✅ Done | Monotonic `seq` with `uk_balls_match_seq`, pessimistic match lock, legal-ball overs, CRR, batting & bowling scorecard, looping `demo` cycles. |
| **M3** Realtime WS fan-out + replay | ✅ Done | `/ws?matchId=<id>&since=<seq>` replays `(since, replayThrough]` in order before live broadcasts; verified 50 concurrent live clients (`< 1s`). |
| **M4** Predictions & leaderboard | ✅ Done | `0-5` / `6-10` / `11+`, locked at over start (including wides/no-balls at ball 0), unique per user/over/cycle, 10 / 3 pts scoring, personal ticket history. |
| **M5** Fan chat, rate limit & moderation | ✅ Done | Realtime WS chat, 5 msgs / 10s / user / match (`HTTP 429`), Gemini moderation + local fallback (`HTTP 422`). |
| **M6** Grounded AI commentary & Ask | ✅ Done | Async per-ball commentary never blocks live feed; Ask the Match answers top scorer/wickets/stats from DB, refuses external topics, verifies numbers verbatim. |
| **M7** Product quality & mobile UX | ✅ Done | Pavilion Editorial responsive UI, sticky mobile bottom dock, loading/empty/error states, ARIA live regions, keyboard focus rings. |
| **G1** Multi-instance Redis Pub/Sub | 📋 Planned | Documented architecture & migration path in `ARCHITECTURE.md` (single-node hub runs on Render free tier). |
| **G2** AI innings summary (3 highlights) | ✅ Done | Persisted in `innings_summaries`, broadcast over WS (`type: "innings_summary"`), exposed via `GET /api/matches/:id/summaries`. |
| **Bonus** Wicket push notifications | ✅ Done | Browser Notification API toggle + live crimson wicket banner (suppressed on initial replay). |
| **Bonus** Offline PWA scorecard | ✅ Done | `manifest.webmanifest`, stitched leather-ball `icon.svg`, Service Worker (`sw.js`), public offline score snapshot. |
| **Bonus** Voice "Ask the Match" | ✅ Done | Web Speech API microphone button + quick-question pills. |

---

## Required API & WebSocket Contract

| Endpoint | Auth | Response / Behavior |
| --- | --- | --- |
| `GET /api/health` | Public | `{ "status": "ok" }` |
| `POST /api/auth/signup` | Public | `{ email, password, name }` → `201` `{ token, user }` |
| `POST /api/auth/login` | Public | `{ email, password }` → `200` `{ token, user }` |
| `GET /api/matches` | Public | Enriched live match summaries |
| `GET /api/matches/:id/balls?since=<seq>` | Public | `{ "balls": [...] }` strictly after `seq` |
| `WS /ws?matchId=<id>&since=<seq>` | Public | JSON frames with `"type": "ball"` and increasing integer `"seq"` (plus `"commentary"`, `"chat"`, `"innings_summary"`) |
| `POST /api/matches/:id/predictions` | Auth | `{ innings, over, bucket }` (`0-5`, `6-10`, `11+`) |
| `GET /api/matches/:id/leaderboard` | Public | Ranked fan leaderboard |
| `POST /api/matches/:id/chat` | Auth | `{ text }` (`429` rate limit, `422` moderation block) |
| `POST /api/matches/:id/ask` | Auth | `{ question }` → `{ "answer": "..." }` |
| `POST /api/matches/:id/simulate` | `ADMIN` | Records one simulated delivery (`403` for `FAN`) |

Additional helpful endpoints: `GET /api/matches/:id`, `GET /api/matches/:id/scorecard`, `GET /api/matches/:id/summaries`, `GET /api/matches/:id/predictions`, `GET /api/matches/:id/chat`, `GET /api/auth/me`, `POST /api/auth/logout`.

---

## AI Usage Log

This project uses AI in **two** places:

1. **In-App Runtime AI (Google Gemini `gemini-2.5-flash`)**
   - **Ball commentary**: async after DB commit, grounded strictly in persisted delivery fields, 60s circuit-breaker cooldown + factual fallback.
   - **Ask the Match**: grounded in PostgreSQL aggregates (`MatchStatsCalculator`), numeric token verifier (`containsOnlyGroundedNumbers`), external topic refusal filter, and deterministic DB fallback.
   - **Chat moderation**: local abuse keyword filter + Gemini `APPROVED`/`BLOCKED` classifier (returns HTTP `422` on block; degrades safely to local rules on provider error/429).
   - **Innings summaries**: 3 concise factual highlights generated after innings end (`AI` or `FALLBACK` source recorded).
   - `thinkingConfig: { thinkingBudget: 0 }` is sent on Gemini 2.5 requests so small token limits always return usable text rapidly.

2. **Development Assistance**
   - AI coding assistants (GitHub Copilot / Antigravity) were used during development to scaffold boilerplate, iterate on Flyway migrations, draft tests, refine the Pavilion Editorial UI, audit the live Render/Vercel deployment, and write documentation. Every change, security rule, and test suite was reviewed, compiled, and verified against live endpoints.
