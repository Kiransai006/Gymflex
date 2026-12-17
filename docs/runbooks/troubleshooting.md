# Troubleshooting runbook

Start with:

```bash
docker compose ps
docker compose logs --tail=100 <service>
docker compose logs | grep <correlation-id>      # from the X-Correlation-Id response header
```

| Symptom | Likely cause | Check or fix |
|---|---|---|
| `mvn verify` fails resolving a version | Version moved or mirror blocks it | `mvn -U verify`; check pins in root pom.xml |
| Service exits: `Schema-validation` | Entity and migration disagree | Fix with a new `V<n>__` migration; edit V1 only before first release |
| Service exits: `password authentication failed` | `.env` changed after the volume was created | `docker compose down -v` (deletes local data) |
| `INTERNAL_TOKEN must be at least 24 characters` | Missing env | Regenerate `.env` |
| 401 on every call after restarting auth | New ephemeral key | Log in again; set `JWT_PRIVATE_KEY_FILE` and mount it |
| 429 | Gateway rate limit | Wait; tune `replenishRate` |
| No gyms listed | Demo data not loaded | `FLYWAY_LOCATIONS` must include `classpath:db/demo` |
| 503 `GYM_SERVICE_UNAVAILABLE` or `PAYMENT_UNCONFIRMED` | Dependency down or slower than 5 s | Check its readiness and logs |
| Slot shows full but nobody confirmed | Active holds | `SELECT status,count(*) FROM bookings GROUP BY 1;` the sweeper runs every 30 s |
| `refund_status` stuck PENDING | payment-service unreachable | Restore it; the sweeper retries |

## Inventory consistency check (should return no rows)

```sql
SELECT s.gym_id, s.slot_start, s.reserved, count(b.id) AS active
FROM slot_inventory s
LEFT JOIN bookings b ON b.gym_id = s.gym_id AND b.status IN ('HELD','CONFIRMED')
     AND s.slot_start >= b.start_at AND s.slot_start < b.end_at
GROUP BY 1,2,3 HAVING s.reserved <> count(b.id);
```

## Useful metrics (management port, `/actuator/prometheus`)

`gymflex_bookings_total{outcome}`, `gymflex_booking_hold_seconds`, `gymflex_payments_total{status}`, `http_server_requests_seconds`, `hikaricp_connections_active`, `jvm_memory_used_bytes`.
