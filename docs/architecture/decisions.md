# Architecture decision records

| # | Decision | Why | Cost / revisit when |
|---|---|---|---|
| 1 | Five deployables in Phase 1; profiles live in auth, approval lives in gym | Less distributed complexity for the first slice | Split out user and admin services when they own real data |
| 2 | Synchronous REST for gym lookup, charge and refund | The caller needs the answer now | Add outbox + SNS/SQS for notifications and reporting (Phase 3) |
| 3 | Capacity enforced by an atomic conditional UPDATE plus a CHECK constraint | Correct under any number of replicas; no distributed lock | A very hot slot serialises on one row |
| 4 | PostgreSQL holds, not Redis TTL keys | Hold and inventory change in one transaction | Needs a sweeper job |
| 5 | RS256 with JWKS | Only auth can mint tokens; no shared signing secret | Key rotation procedure still to be written |
| 6 | Access token in memory, refresh token in HttpOnly SameSite=Strict cookie | Limits theft through XSS and CSRF | Frontend and API must share a site |
| 7 | Shared internal token for service calls | Simple locally | Replace with mTLS or service mesh identity on EKS |
| 8 | A small `common` module | Identical error and security plumbing | Couples releases; keep domain types out |
| 9 | Search filters in memory | Testable, enough for hundreds of gyms | PostGIS and SQL predicates before thousands |
| 10 | Commission is owned and snapshotted by payment | History stays correct when the rate changes | Per-gym rates need a new table |
| 11 | Availability by 20-second polling | No extra infrastructure | Server-sent events if staleness hurts |
| 12 | Explicit transactions in booking | No row lock held across a network call | A reconciliation job is still required |
