#!/usr/bin/env bash
# Applies every migration to scratch databases and tests the constraints that protect
# bookings and money. Needs a PostgreSQL server reachable through the standard PG* variables.
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/../.." && pwd)"
PASS=0; FAIL=0
ok()  { PASS=$((PASS+1)); echo "  PASS  $1"; }
bad() { FAIL=$((FAIL+1)); echo "  FAIL  $1"; }
q()   { psql -X -v ON_ERROR_STOP=1 -qtA -d "$1" -c "$2"; }
expect()   { local got; got="$(q "$1" "$2")"; [[ "$got" == "$3" ]] && ok "$4" || bad "$4 (got '$got', want '$3')"; }
rejected() { if q "$1" "$2" >/dev/null 2>&1; then bad "$3"; else ok "$3"; fi; }

for svc in auth gym booking payment; do
  db="gf_test_$svc"
  dropdb --if-exists "$db"; createdb "$db"
  dir="$ROOT/services/$svc-service/src/main/resources/db"
  for f in $(ls "$dir"/migration/V*.sql | sort -V) $(ls "$dir"/demo/R__*.sql 2>/dev/null || true); do
    psql -X -v ON_ERROR_STOP=1 -q --single-transaction -d "$db" -f "$f" >/dev/null
  done
  ok "$svc migrations apply cleanly"
done

echo "gym data"
expect gf_test_gym "SELECT count(*) FROM gyms WHERE demo AND status='APPROVED'" 10 "10 demo gyms seeded"
expect gf_test_gym "SELECT count(*) FROM gyms WHERE name NOT LIKE 'Demo %'" 0 "every seeded gym is labelled Demo"
expect gf_test_gym "SELECT string_agg(slug, ',') FROM cities WHERE enabled" bhimavaram "only Bhimavaram enabled"
expect gf_test_gym "SELECT count(*) FROM gyms g WHERE NOT EXISTS (SELECT 1 FROM gym_facilities f WHERE f.gym_id=g.id)" 0 "every gym has facilities"
rejected gf_test_gym "UPDATE cities SET is_default=TRUE WHERE slug='eluru'" "second default city rejected"

echo "overbooking under concurrency"
GYM=11111111-1111-1111-1111-111111111111
SLOT="2030-01-01 06:00:00+05:30"
# Same statements as SlotInventoryRepository.
reserve="BEGIN;
INSERT INTO slot_inventory (gym_id, slot_start, capacity, reserved) VALUES ('$GYM','$SLOT',5,0) ON CONFLICT DO NOTHING;
UPDATE slot_inventory SET capacity = GREATEST(5, reserved + 1), reserved = reserved + 1
 WHERE gym_id='$GYM' AND slot_start='$SLOT' AND reserved < 5 RETURNING 'WON';
SELECT pg_sleep(0.05);
COMMIT;"
tmp="$(mktemp -d)"
for i in $(seq 1 60); do psql -X -v ON_ERROR_STOP=1 -qtA -d gf_test_booking -c "$reserve" >"$tmp/$i" 2>&1 & done
wait
won="$(cat "$tmp"/* | grep -c '^WON$' || true)"
errors="$(cat "$tmp"/* | grep -c ERROR || true)"
[[ "$won" == 5 ]] && ok "60 concurrent requests, capacity 5: exactly 5 succeed" || bad "expected 5 winners, got $won"
[[ "$errors" == 0 ]] && ok "no errors under contention" || bad "$errors errors under contention"
expect gf_test_booking "SELECT reserved FROM slot_inventory WHERE gym_id='$GYM'" 5 "reserved equals capacity"
rejected gf_test_booking "UPDATE slot_inventory SET reserved=6 WHERE gym_id='$GYM'" "CHECK constraint blocks direct overbooking"
rm -rf "$tmp"

echo "booking constraints"
ins() { echo "INSERT INTO bookings (id,customer_id,gym_id,owner_id,gym_name,time_zone,start_at,end_at,hours,amount,status,cancel_cutoff_hours,hold_expires_at,idempotency_key,request_hash)
 VALUES (gen_random_uuid(),'$1','$GYM','$GYM','Demo','Asia/Kolkata','$2','$3',1,99,'$4',2,now()+interval '10 min','$5','h')"; }
C=22222222-2222-2222-2222-222222222222
q gf_test_booking "$(ins $C '2030-01-01 06:00+05:30' '2030-01-01 07:00+05:30' HELD k1)"
rejected gf_test_booking "$(ins $C '2030-01-02 06:00+05:30' '2030-01-02 07:00+05:30' HELD k1)" "reused idempotency key rejected"
rejected gf_test_booking "$(ins $C '2030-01-01 06:00+05:30' '2030-01-01 07:00+05:30' HELD k2)" "overlapping booking by same customer rejected"
q gf_test_booking "$(ins $C '2030-01-01 07:00+05:30' '2030-01-01 08:00+05:30' HELD k3)" && ok "back-to-back booking allowed"
q gf_test_booking "UPDATE bookings SET status='CANCELLED' WHERE idempotency_key='k1'"
q gf_test_booking "$(ins $C '2030-01-01 06:00+05:30' '2030-01-01 07:00+05:30' HELD k4)" && ok "slot can be rebooked after cancellation"

echo "payment constraints"
pay() { echo "INSERT INTO payments (id,booking_id,customer_id,gym_id,owner_id,amount,currency,commission_rate,commission_amount,owner_amount,method,status,provider,provider_ref,idempotency_key,request_hash)
 VALUES (gen_random_uuid(),'$GYM','$C','$GYM','$GYM',100,'INR',10,$1,$2,'UPI','$3','SIMULATED','$4','$4','h')"; }
q gf_test_payment "$(pay 10 90 FAILED p0)"
q gf_test_payment "$(pay 10 90 SUCCEEDED p1)" && ok "retry after failed payment allowed"
rejected gf_test_payment "$(pay 10 90 SUCCEEDED p2)" "second successful charge for one booking rejected"
rejected gf_test_payment "$(pay 10 89 FAILED p3)" "commission + owner share must equal amount"

echo "auth constraints"
u() { echo "INSERT INTO users (id,email,password_hash,full_name,role) VALUES (gen_random_uuid(),'$1','x','x','CUSTOMER')"; }
q gf_test_auth "$(u a@example.com)"
rejected gf_test_auth "$(u A@Example.com)" "email uniqueness ignores case"

for svc in auth gym booking payment; do dropdb "gf_test_$svc"; done
echo "$PASS passed, $FAIL failed"
[[ $FAIL -eq 0 ]]
