CREATE TABLE states (
    id   BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    code VARCHAR(5)   NOT NULL UNIQUE,
    name VARCHAR(100) NOT NULL UNIQUE
);

CREATE TABLE districts (
    id       BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    state_id BIGINT       NOT NULL REFERENCES states(id),
    name     VARCHAR(100) NOT NULL,
    UNIQUE (state_id, name)
);

CREATE TABLE cities (
    id          BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    district_id BIGINT           NOT NULL REFERENCES districts(id),
    slug        VARCHAR(100)     NOT NULL UNIQUE,
    name_en     VARCHAR(100)     NOT NULL,
    name_te     VARCHAR(100),
    latitude    DOUBLE PRECISION NOT NULL CHECK (latitude BETWEEN -90 AND 90),
    longitude   DOUBLE PRECISION NOT NULL CHECK (longitude BETWEEN -180 AND 180),
    time_zone   VARCHAR(50)      NOT NULL DEFAULT 'Asia/Kolkata',
    enabled     BOOLEAN          NOT NULL DEFAULT FALSE,
    is_default  BOOLEAN          NOT NULL DEFAULT FALSE
);
-- At most one default city.
CREATE UNIQUE INDEX ux_cities_default ON cities (is_default) WHERE is_default;

CREATE TABLE postal_codes (
    id      BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    city_id BIGINT     NOT NULL REFERENCES cities(id),
    pin     VARCHAR(6) NOT NULL CHECK (pin ~ '^[1-9][0-9]{5}$'),
    UNIQUE (city_id, pin)
);

CREATE TABLE localities (
    id             BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    city_id        BIGINT       NOT NULL REFERENCES cities(id),
    postal_code_id BIGINT       REFERENCES postal_codes(id),
    name           VARCHAR(100) NOT NULL,
    UNIQUE (city_id, name)
);

CREATE TABLE gyms (
    id                  UUID PRIMARY KEY,
    owner_id            UUID             NOT NULL,
    city_id             BIGINT           NOT NULL REFERENCES cities(id),
    name                VARCHAR(120)     NOT NULL,
    description         VARCHAR(2000)    NOT NULL,
    address_line        VARCHAR(300)     NOT NULL,
    pin                 VARCHAR(6)       NOT NULL CHECK (pin ~ '^[1-9][0-9]{5}$'),
    latitude            DOUBLE PRECISION NOT NULL CHECK (latitude BETWEEN -90 AND 90),
    longitude           DOUBLE PRECISION NOT NULL CHECK (longitude BETWEEN -180 AND 180),
    hourly_price        NUMERIC(10,2)    NOT NULL CHECK (hourly_price > 0),
    capacity            INTEGER          NOT NULL CHECK (capacity BETWEEN 1 AND 500),
    open_time           TIME             NOT NULL,
    close_time          TIME             NOT NULL,
    contact_phone       VARCHAR(20),
    cancel_cutoff_hours INTEGER          NOT NULL DEFAULT 2 CHECK (cancel_cutoff_hours BETWEEN 0 AND 168),
    status              VARCHAR(20)      NOT NULL DEFAULT 'PENDING'
                        CHECK (status IN ('PENDING','APPROVED','REJECTED','SUSPENDED')),
    demo                BOOLEAN          NOT NULL DEFAULT FALSE,
    rejection_reason    VARCHAR(500),
    created_at          TIMESTAMPTZ      NOT NULL DEFAULT now(),
    CHECK (close_time > open_time)
);
CREATE INDEX ix_gyms_city_status ON gyms (city_id, status);
CREATE INDEX ix_gyms_owner ON gyms (owner_id);

CREATE TABLE gym_facilities (
    gym_id   UUID        NOT NULL REFERENCES gyms(id) ON DELETE CASCADE,
    facility VARCHAR(40) NOT NULL,
    PRIMARY KEY (gym_id, facility)
);

CREATE TABLE gym_closures (
    gym_id      UUID NOT NULL REFERENCES gyms(id) ON DELETE CASCADE,
    closed_on   DATE NOT NULL,
    PRIMARY KEY (gym_id, closed_on)
);

CREATE TABLE audit_log (
    id         BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    actor_id   UUID         NOT NULL,
    action     VARCHAR(60)  NOT NULL,
    target     VARCHAR(100) NOT NULL,
    detail     VARCHAR(500),
    created_at TIMESTAMPTZ  NOT NULL DEFAULT now()
);
