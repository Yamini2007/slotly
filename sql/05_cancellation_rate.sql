WITH business_booking_stats AS (
    SELECT
        biz.id AS business_id,
        biz.name AS business_name,
        biz.category,
        COUNT(*) AS total_bookings,
        COUNT(*) FILTER (WHERE b.status = 'CANCELLED') AS cancelled_bookings,
        COUNT(*) FILTER (WHERE b.status = 'COMPLETED') AS completed_bookings,
        COUNT(*) FILTER (WHERE b.status = 'CONFIRMED') AS confirmed_bookings
    FROM businesses biz
    JOIN bookings b ON b.business_id = biz.id
    GROUP BY biz.id, biz.name, biz.category
)
SELECT
    business_id,
    business_name,
    category,
    total_bookings,
    cancelled_bookings,
    completed_bookings,
    confirmed_bookings,
    ROUND(100.0 * cancelled_bookings / NULLIF(total_bookings, 0), 2) AS cancellation_rate_pct,
    (
        SELECT ROUND(
            100.0 * COUNT(*) FILTER (WHERE status = 'CANCELLED') / NULLIF(COUNT(*), 0),
            2
        )
        FROM bookings
    ) AS platform_avg_cancellation_pct,
    RANK() OVER (
        ORDER BY (1.0 * cancelled_bookings / NULLIF(total_bookings, 0)) DESC, cancelled_bookings DESC
    ) AS cancellation_rank
FROM business_booking_stats
ORDER BY cancellation_rate_pct DESC, total_bookings DESC;
