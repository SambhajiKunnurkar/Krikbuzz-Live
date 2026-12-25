# Krikbuzz Live — Real-Time AI Cricket Match Centre

A production-ready, full-stack real-time cricket match centre featuring a sequenced WebSocket ball feed with reconnect replay, over-locked fan predictions with auto-scoring, sliding-window rate-limited chat, AI moderation, async Gemini ball commentary, and SQL-grounded match Q&A.

Built for the **India AI Open — Round 2 (Full Stack Developer Build)**.

---

## Live Links & Demo Credentials

- **Frontend (Netlify):** `[https://your-site.netlify.app](https://your-site.netlify.app)` *(replace with your live Netlify URL)*
- **Backend API (Render):** `[https://krikbuzz-live-qx90.onrender.com](https://krikbuzz-live-qx90.onrender.com)`
- **WebSocket Endpoint:** `wss://[krikbuzz-live-qx90.onrender.com/ws?matchId=demo&since=0](https://krikbuzz-live-qx90.onrender.com/ws?matchId=demo&since=0)`
- **Health Check:** `[https://krikbuzz-live-qx90.onrender.com/api/health](https://krikbuzz-live-qx90.onrender.com/api/health)`

### Demo Credentials
| Role | Email | Password |
| :--- | :--- | :--- |
| **ADMIN** | `admin@krikbuzz.live` | `Password123!` |
| **FAN** | Register via **Sign Up** in the app | Any password |

> *Note: The `demo` match runs continuously on a 3-second ball simulator so the scoreboard and feed are always live. Use the `ADMIN` account above to test the manual **Bowl Next** trigger (`POST /api/matches/demo/simulate`).*

---

## Key Features

### Real-Time Match Feed & Reconnect Replay
- **Raw WebSocket Hub (`/ws`)**: Built with Spring's `TextWebSocketHandler` (no STOMP/SockJS overhead) for direct, low-latency fan-out and thread-safe session handling.
- **Sequenced Deliveries (`seq`)**: Every ball is persisted to PostgreSQL with a strictly increasing sequence number (`unique(match_id, seq)`).
- **Buffer-and-Dedupe Replay (`?since=<seq>`)**: When a client reconnects after a drop, incoming live balls are buffered in a `ConcurrentLinkedQueue`, missed balls after `since` are replayed from PostgreSQL in ascending order, and the buffer is flushed with `seq` deduplication so zero deliveries are lost or duplicated.

### Predictions & Live Leaderboard
- **Runs Buckets**: Authenticated fans predict upcoming overs using `0-5`, `6-10`, or `11+` runs buckets.
- **Over-Locking & Uniqueness**: Predictions are rejected with `409 Conflict` if the over has already started/completed or if the fan already submitted a prediction for that over.
- **Auto-Scoring Engine**: On the 6th legal ball of each over, predictions are scored automatically (**+10 pts** exact match, **+3 pts** adjacent bucket) and a `leaderboard_update` event is broadcast over WebSocket.

### Fan Chat, Rate Limiting & AI Moderation
- **Realtime Chat**: Messages are persisted to PostgreSQL and broadcast live over WebSocket.
- **Sliding-Window Rate Limit**: Enforces **5 messages per 10 seconds per user**, returning `429 Too Many Requests` when exceeded.
- **AI Moderation**: Screens messages via the Gemini API (with keyword fallback) and rejects abusive content with **HTTP 422 Unprocessable Content**.

### AI Commentary & SQL-Grounded Match Q&A
- **Async Gemini Commentary**: Runs off the simulator thread using `@Async` and `TransactionSynchronizationManager.afterCommit()` (preventing uncommitted-row race conditions), persisting the generated line and pushing `{ "type": "commentary", "seq", "text" }` via WebSocket.
- **SQL-Grounded Q&A (`POST /api/matches/:id/qa`)**: Aggregates exact score, overs, run rate, boundaries, extras, batter runs, and bowler wickets directly from PostgreSQL and feeds only those verified facts to Gemini—preventing hallucinated numbers.

### Security & Roles
- **Stateless JWT Authentication** with BCrypt password hashing (`FAN` and `ADMIN` roles).
- **Role-Based Access**: Only `ADMIN` users can trigger manual ball simulation (`POST /api/matches/:id/simulate`). `FAN` and unauthenticated requests are blocked with `403`.

### UI/UX — "Floodlight Pitch" Broadcast Design
- Warm obsidian canvas (`#090B09`), stadium Volt Lime (`#D4F639`), Outfield Mint (`#38D9A9`), Signal Terracotta (`#FF6B2C`), and Cricket-Ball Crimson (`#FF3B4E`).
- Built with **Space Grotesk** (`tabular-nums`), **JetBrains Mono**, and **Inter**.
- GPU-accelerated transitions powered by **Motion** (`AnimatePresence`, spring badges, and shared-element `layoutId` tab indicators).

---

## Tech Stack

| Layer | Technologies |
| :--- | :--- |
| **Backend** | Java 21, Spring Boot 4.2.1, Spring Data JPA, Spring Security (JWT), Raw WebSockets (`TextWebSocketHandler`), Maven |
| **Database** | Neon PostgreSQL (serverless Postgres with SSL) |
| **AI** | Google Gemini API (`gemini-2.0-flash`) with graceful local fallbacks |
| **Frontend** | React 19, Vite, Tailwind CSS v4, Motion (`motion/react`), Lucide React |
| **Deployment** | Docker (multi-stage build, tuned JVM flags) on **Render** (Backend) & **Netlify** (Frontend) |

---

## API Reference

### Health & Matches
| Method | Endpoint | Auth | Description |
| :--- | :--- | :--- | :--- |
| `GET` | `/api/health` | Public | Service health check |
| `GET` | `/api/matches` | Public | List matches with computed overs & run rate |
| `GET` | `/api/matches/{id}` | Public | Single match state |
| `GET` | `/api/matches/{id}/balls?since=0` | Public | Sequenced deliveries after `since` |
| `POST` | `/api/matches/{id}/simulate` | `ADMIN` | Manually simulate the next delivery |

### Auth
| Method | Endpoint | Auth | Description |
| :--- | :--- | :--- | :--- |
| `POST` | `/api/auth/signup` | Public | Register a new `FAN` account |
| `POST` | `/api/auth/login` | Public | Authenticate and receive a JWT |

### Predictions, Leaderboard, Chat & Q&A
| Method | Endpoint | Auth | Description |
| :--- | :--- | :--- | :--- |
| `POST` | `/api/matches/{id}/predictions` | `FAN` / `ADMIN` | Submit over prediction (`0-5`, `6-10`, `11+`) |
| `GET` | `/api/matches/{id}/leaderboard` | Public | Ranked prediction scores |
| `GET` | `/api/matches/{id}/chat` | Public | Latest 50 chat messages |
| `POST` | `/api/matches/{id}/chat` | `FAN` / `ADMIN` | Post chat message (rate-limited + AI moderated) |
| `POST` | `/api/matches/{id}/qa` | Public | Ask a SQL-grounded question about the match |

### WebSocket
- **URL:** `ws(s)://<host>/ws?matchId=demo&since=<lastSeq>`
- **Server Events:** `ball`, `commentary`, `chat`, `leaderboard_update`

---

## Project Structure

```text
Krikbuzz-live/
├── backend/
│   ├── src/main/java/com/krikbuzz/backend/
│   │   ├── config/          # SecurityConfig, WebSocketConfig, DataInitializer
│   │   ├── controller/      # Auth, Match, Prediction, Leaderboard, Chat, MatchQa, Health
│   │   ├── model/           # User, Match, Ball, Prediction, ChatMessage
│   │   ├── repository/      # Spring Data JPA repositories
│   │   ├── security/        # JwtService, JwtAuthenticationFilter
│   │   ├── service/         # BallSimulator, PredictionScoring, GeminiCommentary, GeminiModeration
│   │   ├── websocket/       # MatchWebSocketHandler (fan-out + replay buffer)
│   │   └── BackendApplication.java
│   ├── Dockerfile           # Multi-stage Java 21 build tuned for Render 512MB RAM
│   ├── .dockerignore
│   └── pom.xml
└── frontend/
    ├── src/
    │   ├── components/      # ScoreboardHero, BallFeed, PredictionsPanel, ChatPanel, MatchQaPanel, AuthModal
    │   ├── hooks/           # useMatchStream (hydration + auto-reconnecting WS)
    │   ├── lib/             # api.js
    │   ├── App.jsx
    │   └── index.css
    ├── index.html
    ├── vite.config.js
    └── package.json
```

---

## Local Development Setup

### Prerequisites
- Java 21+
- Node.js 18+
- A PostgreSQL database (Neon recommended)
- Optional: Google Gemini API key

### 1. Clone the Repository
```bash
git clone https://github.com/<your-username>/Krikbuzz-live.git
cd Krikbuzz-live
```

### 2. Run the Backend
```powershell
cd backend

$env:DB_URL="jdbc:postgresql://<your-neon-host>/neondb?sslmode=require"
$env:DB_USER="neondb_owner"
$env:DB_PASSWORD="<your-password>"
$env:ADMIN_EMAIL="admin@krikbuzz.live"
$env:ADMIN_PASSWORD="Password123!"
# Optional:
$env:GEMINI_API_KEY="<your-gemini-api-key>"

.\mvnw.cmd clean spring-boot:run
```
Backend runs at `http://localhost:8080`.

### 3. Run the Frontend
```bash
cd frontend
npm install
```

Create `frontend/.env`:
```env
VITE_API_URL=http://localhost:8080
VITE_WS_URL=ws://localhost:8080/ws
```

Start the dev server:
```bash
npm run dev
```
Frontend runs at `http://localhost:5173`.

---

## Deployment

### Backend (Render — Docker)
- **Root Directory:** `backend`
- **Runtime:** Docker (`backend/Dockerfile`)
- **JVM Memory Tuning:** `-XX:+UseSerialGC -Xmx256m -Xss512k` (fits comfortably inside Render's 512MB free tier)
- **Required Env Vars:** `DB_URL`, `DB_USER`, `DB_PASSWORD`, `ADMIN_EMAIL`, `ADMIN_PASSWORD`
- **Optional Env Var:** `GEMINI_API_KEY`

### Frontend (Netlify)
- **Base Directory:** `frontend`
- **Build Command:** `npm run build`
- **Publish Directory:** `dist`
- **Env Vars:**
  - `VITE_API_URL=[https://krikbuzz-live-qx90.onrender.com](https://krikbuzz-live-qx90.onrender.com)`
  - `VITE_WS_URL=wss://[krikbuzz-live-qx90.onrender.com/ws](https://krikbuzz-live-qx90.onrender.com/ws)`

---

## License
Built for the India AI Open Round 2 assessment.