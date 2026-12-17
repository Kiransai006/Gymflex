# Entity relationship diagrams

The Flyway SQL files are the source of truth. IDs that cross services (owner, customer, gym, booking) are plain values with no foreign key.

## auth_db

```mermaid
erDiagram
  users ||--o{ refresh_tokens : has
  users { uuid id PK
          string email "unique, case-insensitive"
          string password_hash
          string role
          string status
          int failed_attempts
          timestamptz locked_until }
  refresh_tokens { uuid id PK
                   uuid family_id
                   string token_hash UK
                   timestamptz expires_at
                   timestamptz revoked_at }
```

## gym_db

```mermaid
erDiagram
  states ||--o{ districts : contains
  districts ||--o{ cities : contains
  cities ||--o{ postal_codes : serves
  cities ||--o{ localities : has
  postal_codes |o--o{ localities : covers
  cities ||--o{ gyms : hosts
  gyms ||--o{ gym_facilities : offers
  gyms ||--o{ gym_closures : closes
  cities { bigint id PK
           string slug UK
           double latitude
           double longitude
           string time_zone
           bool enabled
           bool is_default }
  gyms { uuid id PK
         uuid owner_id
         numeric hourly_price
         int capacity
         time open_time
         time close_time
         string status
         bool demo }
```

`audit_log` records administrator actions. `localities` is modelled but not yet used by any API.

## booking_db

```mermaid
erDiagram
  slot_inventory { uuid gym_id PK
                   timestamptz slot_start PK
                   int capacity
                   int reserved "CHECK 0..capacity" }
  bookings { uuid id PK
             uuid customer_id
             uuid gym_id
             timestamptz start_at
             int hours
             numeric amount
             string status
             string refund_status
             timestamptz hold_expires_at
             string idempotency_key "unique per customer" }
  bookings }o--o{ slot_inventory : "reserves (logical)"
```

## payment_db

```mermaid
erDiagram
  commission_settings { bigint id PK
                        numeric rate_percent
                        uuid set_by }
  payments { uuid id PK
             uuid booking_id "one successful charge"
             numeric amount
             numeric commission_rate
             numeric commission_amount
             numeric owner_amount
             string status
             string idempotency_key UK }
```
