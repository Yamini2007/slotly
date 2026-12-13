-- Phase 3: businesses, services, weekly working hours, and holidays

CREATE TABLE businesses (
    id BIGSERIAL PRIMARY KEY,
    owner_id BIGINT NOT NULL UNIQUE REFERENCES users(id),
    name VARCHAR(120) NOT NULL,
    category VARCHAR(60) NOT NULL,
    description VARCHAR(1000),
    city VARCHAR(80) NOT NULL,
    address VARCHAR(200),
    time_zone VARCHAR(64) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_businesses_city ON businesses (LOWER(city));
CREATE INDEX idx_businesses_name ON businesses (LOWER(name));

CREATE TABLE services (
    id BIGSERIAL PRIMARY KEY,
    business_id BIGINT NOT NULL REFERENCES businesses(id),
    name VARCHAR(120) NOT NULL,
    description VARCHAR(500),
    duration_minutes INT NOT NULL CHECK (duration_minutes > 0 AND duration_minutes <= 480),
    price NUMERIC(10, 2) NOT NULL CHECK (price >= 0),
    active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_services_business_active ON services (business_id, active);

CREATE TABLE working_hours (
    id BIGSERIAL PRIMARY KEY,
    business_id BIGINT NOT NULL REFERENCES businesses(id),
    day_of_week SMALLINT NOT NULL CHECK (day_of_week BETWEEN 1 AND 7),
    start_time TIME,
    end_time TIME,
    closed BOOLEAN NOT NULL DEFAULT FALSE,
    UNIQUE (business_id, day_of_week),
    CHECK (closed = TRUE OR (start_time IS NOT NULL AND end_time IS NOT NULL AND start_time < end_time))
);

CREATE TABLE holidays (
    id BIGSERIAL PRIMARY KEY,
    business_id BIGINT NOT NULL REFERENCES businesses(id),
    holiday_date DATE NOT NULL,
    reason VARCHAR(200),
    UNIQUE (business_id, holiday_date)
);

CREATE INDEX idx_holidays_business_date ON holidays (business_id, holiday_date);
