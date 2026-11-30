# GridPulse UK — EV Smart Charging & Charger Reservation Platform

Full-stack web application built for the **Codibly IT Academy 2026 Recruitment Task**. It enables UK EV drivers to inspect the 3-day electricity generation mix, locate the cleanest contiguous charging window (1–6h) over the next 48 hours, and reserve EV chargers with concurrency-safe scheduling.

## Live Deployment

- **Frontend (Vercel):** _Pending cloud deploy — see [Cloud Deployment Guide](#cloud-deployment-guide-supabase--gcp-cloud-run--vercel)_
- **Backend API (GCP Cloud Run):** _Pending cloud deploy_
- **Database (Supabase PostgreSQL):** Managed PostgreSQL 16

---

## Tech Stack & Monorepo Structure

```text
.
├── backend/             # Java 21 + Spring Boot 3.5.16 (JPA, Flyway, Caffeine, Actuator, Testcontainers)
├── frontend/            # Vue 3.5 + TypeScript + Vite 8 + Tailwind CSS v4 + Chart.js + vue-i18n
├── docker-compose.yml   # Full-stack local orchestration (PostgreSQL 16 + Spring Boot + Nginx SPA)
└── README.md
```

---

## Running Locally

### Option A — Full Stack with Docker Compose (One Command)

Requires Docker Desktop (or Docker Engine + Compose v2):

```bash
docker compose up --build
```

Then open **http://localhost:5173** (Nginx serves the Vue SPA and proxies `/api/*` to the Spring Boot backend, which runs Flyway migrations and seeds 4 EV chargers automatically).

### Option B — Development Mode (Hot Reload)

1. **Start PostgreSQL 16:**
   ```bash
   docker compose up -d postgres
   ```
2. **Start Spring Boot Backend** (`http://localhost:8080`):
   ```bash
   cd backend
   ./mvnw spring-boot:run
   ```
   *(On Windows PowerShell use `.\mvnw.cmd spring-boot:run`.)*
3. **Start Vue 3 Frontend** (`http://localhost:5173`, proxies `/api` to `:8080`):
   ```bash
   cd frontend
   npm install
   npm run dev
   ```

### Running Automated Tests

- **Backend (JUnit 5 + Mockito + Testcontainers PostgreSQL 16 — requires Docker running):**
  ```bash
  cd backend
  ./mvnw test
  ```
- **Frontend (Vitest + Vue Test Utils + TypeScript check):**
  ```bash
  cd frontend
  npm run type-check
  npm run test -- --run
  ```

---

## REST API Summary

| Method | Path | Description |
| :--- | :--- | :--- |
| `GET` | `/api/energy-mix?timezone={IANA}` | 3-day generation mix (`Today`, `Tomorrow`, `Day after`) grouped in user local timezone + 48h `forecastSeries` |
| `GET` | `/api/optimal-window?durationHours={1..6}` | Cleanest strictly contiguous `1–6h` charging window within the rolling next 48 hours |
| `GET` | `/api/chargers` | Lists the 4 seeded EV chargers ordered by code (`CHG-01`..`CHG-04`) |
| `GET` | `/api/reservations?from={iso}&to={iso}` | Active reservations overlapping `[from, to)` with server-computed `isMine` (`X-Client-Id`) |
| `GET` | `/api/reservations/mine?includeCancelled={bool}` | Caller's reservations (requires `X-Client-Id` UUID header) |
| `POST` | `/api/reservations` | Books a charger (`chargerId`, `startTime` on `:00`/`:30` in future, `durationHours` `1–6`) |
| `DELETE` | `/api/reservations/{id}` | Soft-cancels caller's own reservation (`status = CANCELLED`) |

Structured errors return `{ code, message, timestamp }` (e.g., `RESERVATION_CONFLICT` `409`, `START_TIME_IN_PAST` `400`, `INVALID_START_SLOT` `400`, `FORBIDDEN_RESERVATION_ACTION` `403`, `UPSTREAM_UNAVAILABLE` `503`).

---

## Key Architectural & Domain Decisions

1. **Global UTC Forecast Cache with Stale-on-Error Resilience (`Caffeine` + `AtomicReference`):**
   - The backend makes a single upstream call (`[todayUtc - 1d, todayUtc + 3d]`) to the UK Carbon Intensity API and caches it globally in Caffeine for 15 minutes (`Clock`-backed for deterministic tests).
   - If the external API temporarily fails after a prior successful fetch, `ForecastCacheService` serves the last-known-good snapshot flagged with `staleData: true` so the UI informs the user without breaking the app or blocking charger reservations.
   - Upstream timestamps omit seconds (e.g., `2026-11-26T07:30Z`), so the client parses via `OffsetDateTime` -> `Instant` and deduplicates/sorts slots by `from`.

2. **User Local-Timezone Midnight Bucketing & Partial Day-3 Averaging:**
   - The frontend sends the browser's IANA timezone (`?timezone=Europe/Warsaw`), and the backend groups the 3 daily cards using `[dayStart, dayEnd)` midnight boundaries in that `ZoneId`. This aligns the 3-day mix cards, 48h trend chart, and reservation calendar 1:1.
   - Because the UK API generally publishes ~48 hours of forecast data, Day 3 (*Day after tomorrow*) is usually incomplete. Daily averages divide strictly by actual available `intervalCount` (rather than assuming 48) and expose `partial` + `expectedIntervals` (DST-safe) so the UI renders a clear partial-forecast badge.

3. **Rolling-48h Strictly Contiguous Optimal Window:**
   - `EnergyAnalyticsService.findOptimalWindow` evaluates only strictly future `:00`/`:30` intervals (`from > now` through `nextSlot + 48h`), ensuring recommended windows never start in the past and are immediately bookable.
   - Sliding-window scanning enforces strict 30-minute contiguity (`slot[i].to == slot[i+1].from`, never bridging missing-slot gaps) and resolves ties in favor of the earliest window.

4. **Database-Level Concurrency Safety (`btree_gist` Partial Exclusion Constraint):**
   - Alongside service-layer validation, Flyway migration `V1__init_schema.sql` enforces:
     ```sql
     EXCLUDE USING gist (
         charger_id WITH =,
         tstzrange(start_time, end_time, '[)') WITH &&
     ) WHERE (status = 'ACTIVE')
     ```
   - Even under concurrent `POST /api/reservations` requests, PostgreSQL rejects overlapping active bookings on the same charger (`SQLState 23P01` -> HTTP `409 RESERVATION_CONFLICT`), while permitting simultaneous bookings on different chargers, touching back-to-back windows (`[)` half-open interval), and immediate re-booking after soft cancellation.

5. **Zero-Friction Browser-UUID Sessions & Soft Cancellation:**
   - Each browser persists a UUID in `localStorage` sent via `X-Client-Id`. Calendar endpoints compute `isMine` server-side and never expose raw `clientId` values, while cancellations verify ownership (`403`) and record `status = 'CANCELLED'` + `cancelled_at` for auditability and history viewing.

---

## Testing Strategy & Rationale

- **Backend (`15` tests — JUnit 5 + Mockito + Testcontainers PostgreSQL 16):**
  - *Real PostgreSQL via Testcontainers:* Chose real Postgres over H2 because `btree_gist` and `EXCLUDE USING gist` are PostgreSQL-specific; integration tests verify Flyway migrations, the 4 seeded chargers, `:00`/`:30` alignment, `409` overlaps (both service-level and direct DB `23P01` violations), `403` ownership guards, and re-booking after soft cancellation.
  - *Pure Unit Tests for Time & Algorithm Edge Cases:* Verified `OffsetDateTime` parsing without seconds, `Europe/Warsaw` vs `UTC` midnight shifts, partial Day-3 averaging, missing-slot gap skipping, midnight-crossing windows, earliest-start tie-breaking, and Caffeine stale-cache fallback using an injectable `Clock`.
- **Frontend (`6` tests across `4` Vitest suites — Vitest + Vue Test Utils):**
  - Prioritized the highest-risk user journeys: `OptimalWindowCard` duration changes & booking pre-fill, `ReservationForm` pre-fill preservation of charger choice + client-side past-slot guard + `409` conflict rendering, `ChargerCalendarGrid` 4-charger columns / `isMine` vs `Occupied` rendering / midnight-crossing blocks / click-slot-to-book, and RFC 5545 `.ics` & UTF-8 BOM CSV exports.

---

## Bonus Features ("Dodatki")

- **Light & Dark Mode:** Respects OS preference on first load with manual toggle persisted in `localStorage` and synchronized with Chart.js grid/text colors.
- **Bilingual `PL` / `EN` Interface (`vue-i18n`):** Auto-detects browser language with switcher, localized dates/times, and localized backend error messages.
- **Responsive Design:** Adapts cleanly across mobile, tablet, and desktop layouts.
- **48-Hour Clean Energy Trend Chart:** Interactive `Chart.js` line/area chart plotting half-hour clean-% forecasts with a dynamic emerald band highlighting the calculated Optimal Window.
- **One-Click *"Book this optimal window"*:** Smooth-scrolls to the reservation section, jumps the calendar to the window's date, and pre-fills start time & duration.
- **Custom 4-Charger Resource Day-Grid Calendar:** Compares all 4 chargers side-by-side in 30-min increments with midnight-crossing block rendering and click-empty-slot pre-fill.
- **Soft-Cancel History & Calendar/CSV Exports:** *"Show cancelled"* toggle in *My Reservations*, one-click `.ics` (single booking or all active), and UTF-8 BOM `.csv` export.

---

## Cloud Deployment Guide (Supabase + GCP Cloud Run + Vercel)

1. **Database (Supabase):** Create a Supabase project, copy the PostgreSQL JDBC connection string (if using the Transaction Pooler on port `6543`, append `?prepareThreshold=0`). Flyway applies `V1` and `V2` automatically on backend startup.
2. **Backend (GCP Cloud Run via Buildpacks):**
   ```bash
   gcloud run deploy ev-charging-backend \
     --source ./backend \
     --region europe-west1 \
     --allow-unauthenticated \
     --set-env-vars "DATABASE_URL=jdbc:postgresql://<supabase-host>:5432/postgres,DB_USERNAME=<user>,DB_PASSWORD=<pass>,APP_CORS_ALLOWED_ORIGINS=https://<your-app>.vercel.app"
   ```
3. **Frontend (Vercel):** Import the repo in Vercel with **Root Directory** set to `frontend`, **Framework Preset** `Vite`, and environment variable `VITE_API_BASE_URL=https://<your-cloud-run-url>`.
