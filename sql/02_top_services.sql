SELECT
    s.business_id,
    biz.name AS business_name,
    s.id AS service_id,
    s.name AS service_name,
    COUNT(b.id) AS total_bookings,
    SUM(s.price) AS total_revenue,
    ROUND(
        100.0 * SUM(s.price) / NULLIF(
            (
                SELECT SUM(s2.price)
                FROM bookings b2
                JOIN services s2 ON s2.id = b2.service_id
                WHERE b2.business_id = s.business_id
                  AND b2.status = 'COMPLETED'
            ),
            0
        ),
        2
    ) AS business_revenue_share_pct,
    RANK() OVER (
        PARTITION BY s.business_id
        ORDER BY SUM(s.price) DESC, COUNT(b.id) DESC
    ) AS service_rank
FROM services s
JOIN businesses biz ON biz.id = s.business_id
JOIN bookings b ON b.service_id = s.id
WHERE b.status = 'COMPLETED'
GROUP BY s.business_id, biz.name, s.id, s.name
ORDER BY total_revenue DESC, total_bookings DESC
LIMIT 50;
