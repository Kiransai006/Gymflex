#!/usr/bin/env bash
# Runs once, when the PostgreSQL volume is empty. One database and one login per service;
# no service can connect to another service's database.
set -euo pipefail
create() {
  local name="$1" password="$2"
  psql -v ON_ERROR_STOP=1 -v pw="$password" --username "$POSTGRES_USER" <<SQL
CREATE ROLE ${name}_user LOGIN PASSWORD :'pw';
CREATE DATABASE ${name}_db OWNER ${name}_user;
REVOKE ALL ON DATABASE ${name}_db FROM PUBLIC;
SQL
}
create auth "$AUTH_DB_PASSWORD"
create gym "$GYM_DB_PASSWORD"
create booking "$BOOKING_DB_PASSWORD"
create payment "$PAYMENT_DB_PASSWORD"
