# Architecture

## System (Phase 1)

```mermaid
flowchart LR
  B[Browser] --> N[Frontend nginx :3000]
  N -->|/api| G[API Gateway :8080]
  G --- R[(Redis: rate limits)]
  G --> A[Auth :8081]
  G --> Y[Gym :8083]
  G --> K[Booking :8084]
  G -->|admin only| P[Payment :8085]
  A --> DA[(auth_db)]
  Y --> DY[(gym_db)]
  K --> DK[(booking_db)]
  P --> DP[(payment_db)]
```

## Service communication

```mermaid
flowchart LR
  G[Gateway] -. JWKS .-> A[Auth]
  Y[Gym] -. JWKS .-> A
  K[Booking] -. JWKS .-> A
  P[Payment] -. JWKS .-> A
  K -->|GET booking profile + internal token| Y
  K -->|charge / refund + internal token| P
```

Planned (Phase 3): booking and payment write to an outbox, publish to SNS, and fan out to SQS queues (with dead-letter queues) consumed by notification and admin reporting.

## Booking and payment sequence

```mermaid
sequenceDiagram
  participant C as Customer
  participant K as Booking
  participant Y as Gym
  participant P as Payment
  C->>K: POST /api/bookings (Idempotency-Key)
  K->>Y: booking profile
  K->>K: TX: insert HELD, reserve each slot atomically
  K-->>C: 201 HELD, expires in 10 min
  C->>K: POST /api/bookings/{id}/pay (Idempotency-Key)
  K->>K: TX: lock, check HELD, mark payment attempted
  K->>P: charge (no DB transaction open)
  P-->>K: SUCCEEDED or FAILED
  K->>K: TX: lock, confirm (or mark refund pending if released)
  K-->>C: CONFIRMED
```

## Booking states

```mermaid
stateDiagram-v2
  [*] --> HELD
  HELD --> CONFIRMED: payment succeeded
  HELD --> EXPIRED: timer
  HELD --> CANCELLED: customer
  CONFIRMED --> CANCELLED: before cutoff
```

## Ports

| Component | API | Management (internal) |
|---|---:|---:|
| Frontend | 3000 | - |
| Gateway | 8080 | 9080 |
| Auth | 8081 | 9081 |
| Gym | 8083 | 9083 |
| Booking | 8084 | 9084 |
| Payment | 8085 | 9085 |

Reserved: user 8082, notification 8086, review 8087, admin 8088, AIOps 8000.

## Repository

```text
gymflex/
├── frontend/                 React app, unit and browser tests
├── services/
│   ├── common/               web plumbing shared by servlet services (no domain types)
│   ├── api-gateway/ auth-service/ gym-service/ booking-service/ payment-service/
│   └── user-service/ notification-service/ review-service/ admin-service/   (placeholders)
├── database/init/            creates one database and login per service
├── scripts/                  setup-env, smoke-test
├── tests/                    db constraints, domain runner, syntax check
├── docs/                     architecture, api, security, runbooks, learning-notes
├── docker-compose.yml  docker-compose.dev.yml  .env.example  pom.xml
```

Each service holds its own POM, source, tests, migrations and Dockerfile. Terraform, GitOps and AIOps code belong in separate repositories.
