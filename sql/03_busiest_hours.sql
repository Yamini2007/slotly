WITH hourly_counts AS (
    SELECT
        biz.id AS business_id,
        biz.name AS business_name,
        EXTRACT(HOUR FROM b.start_time AT TIME ZONE biz.time_zone)::INT AS local_hour,
        COUNT(*) AS booking_count
    FROM bookings b
    JOIN businesses biz ON biz.id = b.business_id
    WHERE b.status IN ('CONFIRMED', 'COMPLETED')
    GROUP BY biz.id, biz.name, EXTRACT(HOUR FROM b.start_time AT TIME ZONE biz.time_zone)::INT
)
SELECT
    business_id,
    business_name,
    local_hour,
    booking_count,
    ROUND(AVG(booking_count) OVER (PARTITION BY business_id), 2) AS avg_hourly_bookings,
    DENSE_RANK() OVER (
        PARTITION BY business_id
        ORDER BY booking_count DESC, local_hour ASC
    ) AS hour_rank
FROM hourly_counts
ORDER BY booking_count DESC, business_id ASC, local_hour ASC
LIMIT 100;
