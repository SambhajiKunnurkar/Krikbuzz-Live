# Krikbuzz Live — Architecture

## High-Level System Overview

```text
[ React 19 + Vite + Tailwind + Motion (Netlify) ]
          │                          │
          │ HTTPS (REST + JWT)       │ WSS (/ws?matchId=demo&since=<seq>)
          ▼                          ▼
[ Spring Boot 4.2.1 Backend — Java 21 (Render Docker) ]
   ├── Spring Security (Stateless JWT: FAN / ADMIN)
   ├── Raw TextWebSocketHandler (Fan-out + Replay Buffer)
   ├── BallSimulatorService (@Scheduled 3s loop + strike rotation)
   ├── PredictionScoringService (+10 exact / +3 adjacent)
   ├── ChatController (Sliding-window 5 msg / 10s + AI moderation)
   ├── GeminiCommentaryService (@Async afterCommit commentary)
   └── MatchQaController (SQL-grounded stats + Gemini Q&A)
          │
          ├──► Neon PostgreSQL (Matches, Balls, Users, Predictions, Chat)
          └──► Google Gemini API (Commentary, Moderation, Q&A)
```

---

## Core Design Decisions

### 1. Raw WebSockets with Buffer-and-Dedupe Replay
- **Why raw `TextWebSocketHandler`:** Lower overhead and simpler client framing than STOMP/SockJS for high-frequency live sports updates.
- **Zero-loss reconnect (`?since=<seq>`):** Every ball is persisted with a unique `(match_id, seq)` constraint. On reconnect, live deliveries arriving during replay are buffered in a `ConcurrentLinkedQueue`, missed balls after `since` are fetched from PostgreSQL in ascending order, and the buffer is flushed with `seq` deduplication.

### 2. Transactional Consistency & Async AI
- **No uncommitted-row race conditions:** `GeminiCommentaryService.generateAndBroadcast()` is triggered inside `TransactionSynchronizationManager.afterCommit()` using `@Async`, ensuring the ball row is committed before the background thread updates and broadcasts its commentary.
- **Reset safety:** When the `demo` match loops after 20 overs or 10 wickets, `ballRepository.flush()` runs before inserting `seq=1` to avoid unique-constraint conflicts.
- **Graceful fallbacks:** Commentary, moderation, and Q&A all degrade cleanly to deterministic/varied local fallbacks if the Gemini API times out or returns a non-200 status.

### 3. Security & Role-Based Access Control
- Stateless JWT authentication with BCrypt password hashing.
- Public read access for matches, balls, leaderboard, chat history, and AI Q&A (`POST /api/matches/{id}/qa`).
- Authenticated access required for predictions and posting chat messages.
- `ADMIN`-only access enforced on `POST /api/matches/{id}/simulate`.

### 4. Prediction Scoring & Rate Limiting
- Over-locked predictions reject submissions for active/completed overs and duplicate `(match_id, user_id, innings, over)` entries with `409 Conflict`.
- On the 6th legal ball of each over, predictions are scored automatically and a `leaderboard_update` event is broadcast over WebSocket.
- Fan chat enforces a per-user sliding-window limit of 5 messages per 10 seconds (`429`) and screens text via AI moderation (`422`).

### 5. Frontend Architecture
- `useMatchStream` hydrates initial state via REST and maintains an auto-reconnecting WebSocket with exponential backoff.
- Live batting crease (striker `*` + non-striker) and current bowler figures are derived directly from the synchronized ball stream in `BatterStatsBar`.

---

## Deployment
- **Backend:** Multi-stage Dockerfile on Render (`-XX:+UseSerialGC -Xmx256m -Xss512k` tuned for 512MB free tier).
- **Database:** Neon PostgreSQL over SSL.
- **Frontend:** Static Vite build on Netlify (`VITE_API_URL`, `VITE_WS_URL`).