# GridPulse UK

EV smart charging and charger reservation app.

**Stack:** Java 21, Spring Boot 3.5, PostgreSQL 16, Vue 3, TypeScript, Tailwind CSS v4.

- **Live App:** https://res-app-eight.vercel.app/ (Vercel)
- **Backend API:** Render

---

## Running Locally

### Docker Compose (easiest)

```bash
docker compose up --build
```

Open **http://localhost:5173**. Flyway runs migrations and seeds 4 chargers automatically on startup.

### Manual (dev mode)

1. Start Postgres: `docker compose up -d postgres`
2. Backend (`:8080`): `cd backend && ./mvnw spring-boot:run` *(Windows: `.\mvnw.cmd spring-boot:run`)*
3. Frontend (`:5173`): `cd frontend && npm install && npm run dev`

### Tests

- **Backend (16 tests, needs Docker for Testcontainers):** `cd backend && ./mvnw test`
- **Frontend (9 tests):** `cd frontend && npm run type-check && npm run test -- --run`

---

## Key Decisions

- **Preventing double bookings in the database:** Besides checking overlaps in the service layer, I added a PostgreSQL `btree_gist` exclusion constraint. This guarantees two concurrent requests can't book the same charger at the same time, while back-to-back slots and re-booking after cancellation still work.
- **Caching the UK Carbon Intensity API:** The backend caches the forecast in Caffeine for 15 minutes and keeps the last working response as a fallback if the external API fails, so bookings still work and the UI just shows a small warning.
- **No login required for reservations:** To keep the app quick to test, each browser gets a random UUID stored in `localStorage` (`X-Client-Id`). Users can only cancel their own bookings (`403` otherwise), and the API returns `isMine` instead of exposing raw IDs.

---

## Testing

Instead of aiming for 100% coverage on trivial getters or static UI, I focused tests on the parts where a bug would actually break the app or cause bad data:

**Backend (16 tests - JUnit 5, Mockito, Testcontainers)**
- **Booking overlaps & permissions:** Tested with a real Postgres 16 container. Checks `:00`/`:30` slots, rejecting past times, `409` on double bookings, `403` when cancelling another user's booking, and re-booking after cancel.
- **Energy mix & optimal window logic:** Uses a fixed `Clock` to test timezone shifts (`Europe/Warsaw` vs `UTC`), partial Day 3 averages, midnight-crossing windows, missing-slot gaps, and skipping already-booked charger slots.
- **External API & cache:** Checks parsing timestamps without seconds and returning cached data when the UK API fails.
- **Migrations:** Makes sure Flyway runs cleanly and seeds all 4 chargers.

**Frontend (9 tests - Vitest, Vue Test Utils)**
- **Booking flow:** Optimal window pre-fill, blocking past times, and showing `409` conflict errors.
- **Calendar grid:** 4-charger layout, own vs occupied midnight-crossing slots, day switcher label, live preview with conflict detection, and click-to-book.
- **Cancel dialog & exports:** Modal open/close (`Escape`) + confirm, and `.ics` / CSV formatting.
---

## Extra Features

- **48h clean energy chart + segmented mix bars:** Shows how clean energy changes over the next 48 hours with the optimal window highlighted, plus horizontal segmented bars to quickly compare the 3 days.
- **4-charger day-grid with live preview:** 30-minute schedule grid  that shows a live dashed preview of your selected time and highlights conflicts before you submit.
- **Dark/Light mode & PL/EN:** Auto-detects system theme and browser language, with manual toggles in the header.
- **Skeletons & Lazy Loading** Improves the perceived (and not only perceived) speed of the website.
- **Exports:** Download reservations as `.ics` (calendar) or `.csv`.
