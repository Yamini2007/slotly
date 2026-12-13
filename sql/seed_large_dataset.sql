BEGIN;

INSERT INTO users (name, email, password_hash, role, time_zone)
SELECT
    'Owner ' || g,
    'bench.owner' || g || '@slotly.test',
    '$2a$10$benchmarkplaceholderhashonly000000000000000000000000000',
    'OWNER',
    (ARRAY['UTC', 'Asia/Kolkata', 'America/New_York', 'Europe/London', 'Asia/Tokyo'])[1 + (g % 5)]
FROM generate_series(1, 50) AS g
ON CONFLICT (email) DO NOTHING;

INSERT INTO users (name, email, password_hash, role, time_zone)
SELECT
    'Customer ' || g,
    'bench.customer' || g || '@slotly.test',
    '$2a$10$benchmarkplaceholderhashonly000000000000000000000000000',
    'CUSTOMER',
    (ARRAY['UTC', 'Asia/Kolkata', 'America/New_York', 'Europe/London', 'Asia/Tokyo'])[1 + (g % 5)]
FROM generate_series(1, 2000) AS g
ON CONFLICT (email) DO NOTHING;

INSERT INTO businesses (owner_id, name, category, description, city, address, time_zone)
SELECT
    u.id,
    'Studio ' || row_number() OVER (ORDER BY u.id),
    (ARRAY['Salon', 'Healthcare', 'Fitness', 'Consulting', 'Auto'])[1 + (u.id % 5)],
    'Benchmark business profile',
    (ARRAY['Bengaluru', 'New York', 'London', 'Austin', 'Tokyo'])[1 + (u.id % 5)],
    (100 + u.id) || ' Market St',
    u.time_zone
FROM users u
WHERE u.email LIKE 'bench.owner%@slotly.test'
ON CONFLICT (owner_id) DO NOTHING;

INSERT INTO services (business_id, name, description, duration_minutes, price, active)
SELECT
    b.id,
    svc.name || ' ' || svc.idx,
    'Benchmark service',
    svc.duration,
    svc.price,
    TRUE
FROM businesses b
CROSS JOIN (
    VALUES
        (1, 'Express Session', 30, 35.00),
        (2, 'Standard Session', 45, 65.00),
        (3, 'Deep Consultation', 60, 110.00),
        (4, 'Premium Package', 90, 175.00)
) AS svc(idx, name, duration, price);

INSERT INTO working_hours (business_id, day_of_week, start_time, end_time, closed)
SELECT
    b.id,
    d.day_num::SMALLINT,
    CASE WHEN d.day_num <= 6 THEN TIME '08:00' ELSE NULL END,
    CASE WHEN d.day_num <= 6 THEN TIME '20:00' ELSE NULL END,
    d.day_num = 7
FROM businesses b
CROSS JOIN generate_series(1, 7) AS d(day_num)
ON CONFLICT (business_id, day_of_week) DO NOTHING;

WITH biz_list AS (
    SELECT id AS business_id, row_number() OVER (ORDER BY id) AS biz_idx
    FROM businesses
),
cust_list AS (
    SELECT id AS customer_id, row_number() OVER (ORDER BY id) AS cust_idx, COUNT(*) OVER () AS total_custs
    FROM users
    WHERE email LIKE 'bench.customer%@slotly.test'
),
svc_list AS (
    SELECT id AS service_id, business_id, row_number() OVER (PARTITION BY business_id ORDER BY id) AS svc_idx
    FROM services
),
slots AS (
    SELECT
        b.business_id,
        b.biz_idx,
        s AS slot_idx,
        TIMESTAMP WITH TIME ZONE '2026-01-01 08:00:00+00'
            + ((s / 10) * INTERVAL '1 day')
            + ((s % 10) * INTERVAL '1 hour') AS start_time
    FROM biz_list b
    CROSS JOIN generate_series(0, 799) AS s
)
INSERT INTO bookings (business_id, service_id, customer_id, start_time, end_time, status, reminder_sent)
SELECT
    sl.business_id,
    sv.service_id,
    c.customer_id,
    sl.start_time,
    sl.start_time + INTERVAL '45 minutes',
    CASE
        WHEN (sl.slot_idx + sl.biz_idx) % 10 IN (0, 1) THEN 'CANCELLED'
        WHEN sl.slot_idx >= 720 THEN 'CONFIRMED'
        ELSE 'COMPLETED'
    END,
    TRUE
FROM slots sl
JOIN svc_list sv
    ON sv.business_id = sl.business_id
   AND sv.svc_idx = 1 + ((sl.slot_idx + sl.biz_idx) % 4)
JOIN cust_list c
    ON c.cust_idx = 1 + ((sl.biz_idx * 37 + (sl.slot_idx % 200)) % c.total_custs);

ANALYZE;

COMMIT;
