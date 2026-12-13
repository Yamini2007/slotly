WITH customer_visits AS (
    SELECT
        b.business_id,
        biz.name AS business_name,
        u.id AS customer_id,
        u.name AS customer_name,
        u.email AS customer_email,
        COUNT(*) AS visit_count,
        SUM(s.price) AS total_spent,
        MIN(b.start_time) AS first_visit,
        MAX(b.start_time) AS last_visit
    FROM bookings b
    JOIN businesses biz ON biz.id = b.business_id
    JOIN users u ON u.id = b.customer_id
    JOIN services s ON s.id = b.service_id
    WHERE b.status IN ('CONFIRMED', 'COMPLETED')
    GROUP BY b.business_id, biz.name, u.id, u.name, u.email
    HAVING COUNT(*) >= 2
)
SELECT
    business_id,
    business_name,
    customer_id,
    customer_name,
    customer_email,
    visit_count,
    total_spent,
    first_visit,
    last_visit,
    ROW_NUMBER() OVER (
        PARTITION BY business_id
        ORDER BY visit_count DESC, total_spent DESC
    ) AS loyalty_rank
FROM customer_visits
WHERE total_spent >= (
    SELECT COALESCE(AVG(cv2.total_spent), 0)
    FROM customer_visits cv2
    WHERE cv2.business_id = customer_visits.business_id
)
ORDER BY visit_count DESC, total_spent DESC
LIMIT 100;
