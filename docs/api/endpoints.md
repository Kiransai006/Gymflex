# API endpoints (Phase 1)

All paths go through the gateway. Errors use `application/problem+json` with a `code`. OpenAPI is generated per service (`/v3/api-docs`).

## Auth

| Method and path | Access | Notes |
|---|---|---|
| POST /api/auth/register | public | `email, password, fullName, phone?, role` (CUSTOMER or OWNER) |
| POST /api/auth/login | public | returns `accessToken`; sets refresh cookie |
| POST /api/auth/refresh | cookie | needs `X-Requested-With` |
| POST /api/auth/logout | cookie | needs `X-Requested-With` |
| GET /api/auth/me | any user | |

## Gyms and locations

| Method and path | Access | Notes |
|---|---|---|
| GET /api/gyms | public | `city, q, pin, maxPrice, facility (repeat), lat, lon, radiusKm, sort=price\|distance` |
| GET /api/gyms/{id} | public | contact phone only when logged in |
| GET /api/facilities, /api/locations/cities | public | |
| POST, GET /api/owner/gyms | OWNER | submit and list own gyms |
| GET /api/admin/gyms?status= | ADMIN | |
| POST /api/admin/gyms/{id}/decision | ADMIN | `approve, reason?` |
| GET, POST /api/admin/locations/cities | ADMIN | list all; add state, district, city, PINs |
| PATCH /api/admin/locations/cities/{id} | ADMIN | `enabled` |
| POST /api/admin/locations/cities/{id}/pins | ADMIN | `pins` |
| GET /api/admin/audit | ADMIN | |

Add a city (then PATCH it to enabled):

```json
{"stateCode":"KA","stateName":"Karnataka","district":"Mysuru","slug":"mysuru","nameEn":"Mysuru",
 "latitude":12.2958,"longitude":76.6394,"pins":["570001"]}
```

## Booking

| Method and path | Access | Notes |
|---|---|---|
| GET /api/availability?gymId&date | public | remaining places per hour |
| POST /api/bookings | CUSTOMER | `Idempotency-Key`; `gymId, date, startTime, hours` |
| POST /api/bookings/{id}/pay | CUSTOMER | `Idempotency-Key`; `method, simulate=SUCCESS\|FAILURE` |
| POST /api/bookings/{id}/cancel | CUSTOMER | |
| GET /api/bookings, /api/bookings/{id} | CUSTOMER | own bookings only |

Codes: `SLOT_FULL`, `OVERLAPPING_BOOKING`, `TOO_MANY_HOLDS`, `HOLD_EXPIRED`, `PAYMENT_FAILED` (402), `PAYMENT_UNCONFIRMED` (503, retry with the same key), `IDEMPOTENCY_KEY_REUSED` (422), `NOT_CANCELLABLE`.

## Payment

| Method and path | Access |
|---|---|
| GET /api/admin/payments | ADMIN |
| GET, POST /api/admin/commission | ADMIN (`ratePercent`) |

## Internal (never routed by the gateway; `X-Internal-Token`)

- GET gym:/internal/gyms/{id}/booking-profile
- POST payment:/internal/payments
- POST payment:/internal/payments/refunds
