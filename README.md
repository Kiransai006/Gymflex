# GymFlex

Hourly gym booking marketplace, launching in Bhimavaram. **Phase 1 vertical slice. Not production ready.**

## Verification status (read this first)

| Area | Status |
|---|---|
| Database migrations, overbooking, idempotency and money constraints | Tested on PostgreSQL 16: 21 checks pass |
| Framework-free Java domain logic | 16 JUnit tests pass (plain `javac`) |
| React frontend | Type-check and build pass, 10 unit tests, 3 Playwright tests against a **stubbed** API |
| Spring Boot services and gateway | Compiled with JDK 25; all 71 unit and Testcontainers integration tests pass |
| `AuthFlowIT`, `OverbookingIT` | Run on JDK 25: 4/4 integration tests pass |
| Dockerfiles, full stack, `scripts/smoke-test.sh` | **Never run.** Compose file passes `docker compose config` |

The Maven build and tests have been run. A complete Docker Compose deployment and `scripts/smoke-test.sh` are still unverified.

## Prerequisites

| Tool | Version |
|---|---|
| JDK | 25 |
| Maven | 3.9+ |
| Node.js | 22.22+ |
| Docker with Compose v2 | current; about 6 GB free RAM |
| curl, jq, openssl | for scripts |

## Versions

Java 25 · Spring Boot 4.1.3 · Spring Cloud 2025.1.3 · springdoc 3.1.1 · PostgreSQL 16 · Redis 7 · React 19 · React Router 8 · Vite 8 · Tailwind 4 · TypeScript 5.9.
Boot 3.5 left open-source support in June 2026, so the 4.1 line is used. Exact frontend versions are in `frontend/package-lock.json`.

## First build

```bash
mvn -B verify                      # compile, unit tests, Testcontainers tests, JaCoCo (needs Docker)
bash scripts/setup-env.sh          # writes .env with random secrets
docker compose up --build -d       # first run takes several minutes
bash scripts/smoke-test.sh         # end-to-end check
```

Open http://localhost:3000.

| Account (development only) | Password in `.env` |
|---|---|
| customer@demo.gymflex.test | `DEMO_PASSWORD` |
| owner@demo.gymflex.test | `DEMO_PASSWORD` |
| admin@gymflex.test | `ADMIN_PASSWORD` |

Swagger UI per service (use the dev override): `docker compose -f docker-compose.yml -f docker-compose.dev.yml up -d`, then http://localhost:8083/swagger-ui.html (8081 auth, 8084 booking, 8085 payment).

## Other tests

```bash
tests/domain/run_domain_tests.sh                       # needs the JUnit console jar (apt install junit5)
PGHOST=localhost PGUSER=postgres PGPASSWORD=... tests/db/run_db_tests.sh   # creates and drops gf_test_* databases
cd frontend && npm ci && npm test && npm run build
npx playwright install chromium && npm run e2e
```

## Frontend development

`docker compose up -d` for the backend, then `cd frontend && npm run dev` (stop the compose `frontend` service first; both use port 3000).

## Built in Phase 1

- Register and log in (customer, owner), rotating refresh tokens, lockout
- Gym discovery: city, PIN, text, price, facilities, distance, map
- Owner gym submission, admin approve or reject, audit log
- Enable cities (UI) and add states, cities and PINs (API)
- Availability, 1–4 hour holds, expiry, simulated payment, cancellation and simulated refund
- Configurable commission; English and Telugu on navigation, landing and discovery

## Not built

- QR check-in, completed and no-show states, notifications, reviews, ratings, favourites, profile editing
- Razorpay test mode and webhooks, day passes, packages, promotions, referrals, disputes
- Gym photos and uploads, editing a listing or price, closures UI, per-weekday hours, women-only time slots
- Owner booking calendar and revenue; admin user suspension, analytics, health and booking screens
- SQS/SNS and outbox, Redis caching, k6, failure simulation, log shipping, trace export
- `user`, `notification`, `review`, `admin` and AIOps services

## Known limitations and assumptions

- No dependency, container or secret scan has run on the Java side.
- Opening hours are one daily window in whole hours. Prices are per person per hour, with no tax or fees.
- Two browser tabs refreshing at the same moment can trigger reuse detection and log you out.
- The ephemeral JWT key (development) changes on every auth-service restart.
- If a payment is still in flight when its hold expires and booking-service then crashes, a charge could remain unrefunded. A reconciliation job is needed before real money.
- Legal pages are placeholders. Telugu text needs native review. Card artwork is a gradient, not photography.
- City coordinates are approximate. All seeded gyms are fictional.

## Documentation

- [Requirements](docs/architecture/requirements.md) · [Architecture and diagrams](docs/architecture/architecture.md) · [Data model](docs/architecture/data-model.md)
- [Decisions](docs/architecture/decisions.md) · [API](docs/api/endpoints.md) · [Security](docs/security/security.md)
- [Troubleshooting](docs/runbooks/troubleshooting.md) · [Learning notes](docs/learning-notes/milestone-1.md) · [Roadmap](docs/architecture/roadmap.md)
