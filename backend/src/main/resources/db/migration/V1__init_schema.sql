CREATE EXTENSION IF NOT EXISTS btree_gist;

CREATE TABLE chargers (
    id             UUID PRIMARY KEY,
    code           VARCHAR(32)  NOT NULL UNIQUE,
    name           VARCHAR(120) NOT NULL,
    location       VARCHAR(200) NOT NULL,
    power_kw       INTEGER      NOT NULL CHECK (power_kw > 0),
    connector_type VARCHAR(32)  NOT NULL
);

CREATE TABLE reservations (
    id             UUID        PRIMARY KEY,
    charger_id     UUID        NOT NULL REFERENCES chargers(id),
    client_id      UUID        NOT NULL,
    start_time     TIMESTAMPTZ NOT NULL,
    end_time       TIMESTAMPTZ NOT NULL,
    duration_hours INTEGER     NOT NULL CHECK (duration_hours BETWEEN 1 AND 6),
    status         VARCHAR(16) NOT NULL CHECK (status IN ('ACTIVE', 'CANCELLED')),
    created_at     TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    cancelled_at   TIMESTAMPTZ,
    CONSTRAINT chk_reservation_time_order CHECK (end_time > start_time),
    CONSTRAINT excl_active_charger_overlap
        EXCLUDE USING gist (
            charger_id WITH =,
            tstzrange(start_time, end_time, '[)') WITH &&
        ) WHERE (status = 'ACTIVE')
);

CREATE INDEX idx_reservations_client_start ON reservations (client_id, start_time DESC);
CREATE INDEX idx_reservations_active_range ON reservations (start_time, end_time) WHERE status = 'ACTIVE';
