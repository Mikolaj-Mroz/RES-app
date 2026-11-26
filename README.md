# UK EV Smart Charging & Charger Reservation Platform

Full-stack web application built for the **Codibly IT Academy 2026 Recruitment Task**. It helps EV drivers check the UK electricity generation mix for the next three days, find the cleanest contiguous charging window (1–6h), and reserve EV chargers with concurrency-safe scheduling.

## Live Deployment

- **Frontend (Vercel):** _TBD_
- **Backend API (GCP Cloud Run):** _TBD_
- **Database (Supabase PostgreSQL):** Managed PostgreSQL 16

## Tech Stack & Monorepo Structure

```text
.
├── backend/             # Java 21 + Spring Boot 3.5 (REST API, Caffeine cache, Flyway, JPA)
├── frontend/            # Vue 3 + TypeScript + Vite 8 + Tailwind CSS v4 + vue-chartjs + vue-i18n
├── docker-compose.yml   # Local PostgreSQL 16 (and full-stack setup in final step)
└── README.md
```

## Local Development

### 1. Start PostgreSQL

Copy `.env.example` to `.env` if you want custom credentials, or run with defaults:

```bash
docker compose up -d postgres
```

### 2. Backend & Frontend

_Detailed backend (`./mvnw`) and frontend (`npm run dev`) startup commands will be added as each application is scaffolded._

## Key Architectural & Domain Decisions

_To be documented alongside implementation (timezone-bucketed global caching, contiguous rolling-48h optimal window, partial Day-3 averaging, PostgreSQL `btree_gist` exclusion constraint, per-browser UUID ownership & soft cancellation)._

## Testing Strategy

_To be documented alongside backend (JUnit 5 + Testcontainers PostgreSQL 16) and frontend (Vitest + Vue Test Utils) test suites._

## Bonus Features ("Dodatki")

- Light / Dark theme (system preference + manual toggle)
- Polish / English (`PL` / `EN`) UI with automatic locale detection
- 48h Clean Energy Trend line chart with Optimal Window highlight band
- One-click *"Book this optimal window"* pre-fill
- Custom 4-charger Resource Day-Grid calendar
- Export reservations to `.ics` (iCalendar) and CSV
