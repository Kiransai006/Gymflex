# Milestone 1 learning notes

## 1. Booking engine

| Question | Answer |
|---|---|
| What | Holds and confirms hourly places: `booking-service` |
| Why | Two people must never get the last place |
| Internals | `UPDATE ... SET reserved = reserved+1 WHERE reserved < capacity`. PostgreSQL locks the row; a waiting update re-evaluates the WHERE after the first commits (READ COMMITTED) |
| Talks to | gym (profile), payment (charge, refund) over REST |
| Implementation | `BookingService.java`, `SlotInventoryRepository.java`, `V1__booking.sql` |
| Security | Owner-scoped queries; price comes from the server, never the client |
| Testing | `tests/db/run_db_tests.sh` (60 concurrent sessions), `OverbookingIT` |
| Failure modes | Gym service down, hold expiry during payment, sweeper stopped |
| Troubleshoot | Inventory query in the runbook; `gymflex_bookings_total` |
| Interview | "I made capacity a single atomic statement with a constraint behind it, so correctness does not depend on application locks or replica count." |

Config to understand: `hold-ttl` (how long inventory is blocked unpaid), `max-active-holds` (anti-hoarding), `FOR UPDATE SKIP LOCKED` (parallel sweepers).

## 2. Authentication

| Question | Answer |
|---|---|
| What / why | `auth-service` issues identity others can verify without calling it per request |
| Internals | Signs JWT with RSA private key; others cache the public key from JWKS and check signature, issuer, expiry |
| Talks to | Pulled by gateway and services |
| Implementation | `SecurityConfig.java`, `AuthService.java`, `common/SecuritySupport.java` |
| Security | Short access lifetime; refresh rotation with reuse detection |
| Testing | `AuthRulesTest`, `AuthFlowIT` |
| Failure modes | Key change invalidates tokens; JWKS unreachable on cold start; clock skew |
| Troubleshoot | Decode the token locally, compare `kid` with `/.well-known/jwks.json` |
| Interview | Explain why revocation is hard with JWTs and how short TTL plus stateful refresh addresses it |

`noRollbackFor = ApiException.class` matters: without it the failed-login counter would roll back.

## 3. API gateway

| Question | Answer |
|---|---|
| What / why | One public entry: routing, coarse authorization, rate limiting |
| Internals | Reactive filter chain; Redis token bucket (`replenishRate` per second, `burstCapacity`) |
| Talks to | Every service over HTTP; Redis |
| Security | Deny by default; /internal and /actuator never routed |
| Testing | Last three checks in `smoke-test.sh` |
| Failure modes | Redis down (limiter fails open); upstream slow (`response-timeout`) |
| Troubleshoot | 404 means no route; 401/403 means security rules |
| Interview | Why services still validate tokens: the network is not a trust boundary |

## 4. Payment idempotency

| Question | Answer |
|---|---|
| What / why | Retries must not charge twice |
| Internals | Unique key + request hash; partial unique index allows one successful charge per booking |
| Talks to | Called by booking only |
| Security | Internal token; no card data anywhere |
| Testing | Payment constraint checks; `CommissionSplitTest` |
| Failure modes | Timeout with unknown outcome: retry with the **same** key |
| Interview | Idempotency keys cover retries; the booking-level index covers clients that generate new keys |

## 5. Observability

Actuator probes (liveness = restart me; readiness = send traffic), Micrometer metrics with low-cardinality tags, ECS JSON logs, correlation IDs. Trace IDs come from the OpenTelemetry starter; exporting to Jaeger is not configured yet.

## Exercises

1. Run `mvn -B verify`; fix each failure and record cause and fix in the runbook.
2. Replace the conditional UPDATE with read-then-write, run `OverbookingIT`, and explain the failure.
3. Stop payment-service during a payment. Trace the booking until it settles.
4. Add a Prometheus container and graph booking success rate.
5. Mount a persistent signing key and design rotation with two keys in JWKS.

## Revision questions

1. Why is no database transaction open during the charge call?
2. What does `SKIP LOCKED` change when two replicas sweep?
3. Why store timestamps in UTC when every gym is in India today?
4. Why must liveness not depend on the database?

## Interview questions

1. Design a booking system that cannot oversell. What breaks at 100x load?
2. 401 versus 403: where does each come from here?
3. When would you move from REST to events between booking and payment?
4. How would you roll out a breaking database change with zero downtime?
