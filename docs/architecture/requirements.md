# Application requirements

Status: **P1** built (see README for verification level), **P2+** planned.

## Functional

| ID | Requirement | Status |
|---|---|---|
| C1 | Register, log in | P1 |
| C2 | Discover by location, PIN, distance, price, facilities; map | P1 |
| C3 | Filter by rating | P2 (needs reviews) |
| C4 | Availability; book 1–4 consecutive hours | P1 |
| C5 | Pay (simulated), see confirmation | P1 |
| C6 | Booking history, cancel eligible bookings, refund status | P1 |
| C7 | QR check-in, notifications, reviews, favourites | P2 |
| O1 | Register as owner, submit gym with location, hours, price, capacity, facilities | P1 |
| O2 | Photos, listing editor, closures, calendar, check-in, revenue, review replies | P2 |
| A1 | Approve or reject gyms; audit those actions | P1 |
| A2 | Manage states, cities, PINs without code changes | P1 |
| A3 | Configure commission | P1 |
| A4 | Users, suspensions, disputes, promotions, analytics, health | P2 |
| B1 | Day passes, packages, referrals, discounts | P2 |

## Business rules

- A slot is one hour. A booking covers 1–4 consecutive hours, up to 30 days ahead.
- A hold lasts 10 minutes. A customer may have 3 pending holds and no overlapping bookings.
- Price is captured when the hold is created. Commission is captured when payment is made.
- Cancellation of a confirmed booking is free until the gym's cutoff (default 2 hours) and refunds in full.
- Only approved gyms in enabled cities are visible and bookable.

## Non-functional

| Area | Target |
|---|---|
| Correctness | No overbooking, no double charge, money in exact decimals |
| Time | Stored UTC; shown in the gym city's zone (Asia/Kolkata) |
| Security | OWASP ASVS Level 2 as the goal; see security.md |
| Latency (proposed SLO) | p95 under 500 ms for search, under 1 s for hold |
| Availability (proposed SLO) | 99.5% monthly at launch |
| Operability | Health probes, Prometheus metrics, JSON logs, correlation IDs |

SLO figures are proposals and have not been load tested.
