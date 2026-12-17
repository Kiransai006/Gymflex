#!/usr/bin/env bash
# End-to-end check of the running stack (docker compose up). Needs curl and jq.
set -euo pipefail
cd "$(dirname "$0")/.."
set -a; . ./.env; set +a
BASE="${BASE:-http://localhost:3000}"
GATEWAY="${GATEWAY:-http://localhost:8080}"
fail() { echo "FAIL: $*" >&2; exit 1; }
check() { [[ "$1" == "$2" ]] && echo "ok   $3" || fail "$3 (got '$1', want '$2')"; }
req() { curl -sS -H 'Content-Type: application/json' -H 'X-Requested-With: gymflex' "$@"; }
code() { req -o /dev/null -w '%{http_code}' "$@"; }
login() { req -d "$(jq -n --arg e "$1" --arg p "$2" '{email:$e,password:$p}')" "$BASE/api/auth/login" | jq -er .accessToken; }

CUSTOMER=$(login customer@demo.gymflex.test "$DEMO_PASSWORD"); echo "ok   customer login"
OWNER=$(login owner@demo.gymflex.test "$DEMO_PASSWORD");       echo "ok   owner login"
ADMIN=$(login "$ADMIN_EMAIL" "$ADMIN_PASSWORD");               echo "ok   admin login"
C=(-H "Authorization: Bearer $CUSTOMER"); O=(-H "Authorization: Bearer $OWNER"); A=(-H "Authorization: Bearer $ADMIN")

GYMS=$(req "$BASE/api/gyms?city=bhimavaram&sort=price")
[[ $(jq length <<<"$GYMS") -ge 10 ]] && echo "ok   demo gyms listed" || fail "expected 10+ gyms"
GYM=$(jq -r '.[0].id' <<<"$GYMS")

DATE=$(TZ=Asia/Kolkata date -d "+$((2 + RANDOM % 20)) days" +%F)
START=$(req "$BASE/api/availability?gymId=$GYM&date=$DATE" | jq -er '[.[]|select(.remaining>0)][0].startTime')
BODY=$(jq -n --arg g "$GYM" --arg d "$DATE" --arg s "$START" '{gymId:$g,date:$d,startTime:$s,hours:1}')
KEY="smoke-$(date +%s)-$RANDOM"
ID=$(req "${C[@]}" -H "Idempotency-Key: $KEY" -d "$BODY" "$BASE/api/bookings" | jq -er .id); echo "ok   slot held"
check "$(req "${C[@]}" -H "Idempotency-Key: $KEY" -d "$BODY" "$BASE/api/bookings" | jq -r .id)" "$ID" "repeat hold returns same booking"

check "$(code "${C[@]}" -H "Idempotency-Key: $KEY-a" -d '{"method":"UPI","simulate":"FAILURE"}' "$BASE/api/bookings/$ID/pay")" 402 "declined payment"
check "$(req "${C[@]}" -H "Idempotency-Key: $KEY-b" -d '{"method":"UPI","simulate":"SUCCESS"}' "$BASE/api/bookings/$ID/pay" | jq -r .status)" CONFIRMED "payment confirms booking"
check "$(req "${C[@]}" -H "Idempotency-Key: $KEY-c" -d '{"method":"UPI","simulate":"SUCCESS"}' "$BASE/api/bookings/$ID/pay" | jq -r .status)" CONFIRMED "second pay does not double charge"
check "$(req "${A[@]}" "$BASE/api/admin/payments" | jq --arg id "$ID" '[.[]|select(.bookingId==$id and .status=="SUCCEEDED")]|length')" 1 "exactly one successful charge"
check "$(req -X POST "${C[@]}" "$BASE/api/bookings/$ID/cancel" | jq -r '.status+"/"+.refundStatus')" CANCELLED/REFUNDED "cancel and refund"

NEW=$(req "${O[@]}" -d '{"citySlug":"bhimavaram","name":"Demo Smoke Gym","description":"Test listing","addressLine":"Demo address","pin":"534201","latitude":16.54,"longitude":81.52,"hourlyPrice":"75.00","capacity":5,"openTime":"06:00","closeTime":"20:00","facilities":["CARDIO"]}' "$BASE/api/owner/gyms" | jq -er .id)
check "$(code "$BASE/api/gyms/$NEW")" 404 "pending gym is hidden"
check "$(req "${A[@]}" -d '{"approve":true}' "$BASE/api/admin/gyms/$NEW/decision" | jq -r .status)" APPROVED "admin approval"
check "$(code "$BASE/api/gyms/$NEW")" 200 "approved gym is public"
# The approved test listing stays in the local database. Reset with: docker compose down -v

check "$(code "${C[@]}" "$BASE/api/admin/gyms")" 403 "customer blocked from admin API"
check "$(code "$BASE/api/bookings")" 401 "anonymous blocked from bookings"
check "$(code "$GATEWAY/internal/gyms/$GYM/booking-profile")" 401 "internal API not exposed"
echo "All smoke checks passed."
