CREATE TABLE bookings (
    id BIGSERIAL PRIMARY KEY,
    business_id BIGINT NOT NULL REFERENCES businesses(id),
    service_id BIGINT NOT NULL REFERENCES services(id),
    customer_id BIGINT NOT NULL REFERENCES users(id),
    start_time TIMESTAMPTZ NOT NULL,
    end_time TIMESTAMPTZ NOT NULL,
    status VARCHAR(20) NOT NULL CHECK (status IN ('CONFIRMED', 'CANCELLED', 'COMPLETED')),
    notes VARCHAR(500),
    reminder_sent BOOLEAN NOT NULL DEFAULT FALSE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CHECK (start_time < end_time)
);

ALTER TABLE bookings
    ADD CONSTRAINT no_overlapping_confirmed_bookings
    EXCLUDE USING gist (
        business_id WITH =,
        tstzrange(start_time, end_time, '[)') WITH &&
    )
    WHERE (status IN ('CONFIRMED', 'COMPLETED'));

CREATE INDEX idx_bookings_business_time ON bookings (business_id, start_time, end_time);
CREATE INDEX idx_bookings_customer_start ON bookings (customer_id, start_time DESC);
CREATE INDEX idx_bookings_service_status ON bookings (service_id, status);
CREATE INDEX idx_bookings_reminder ON bookings (status, reminder_sent, start_time)
    WHERE status = 'CONFIRMED' AND reminder_sent = FALSE;
