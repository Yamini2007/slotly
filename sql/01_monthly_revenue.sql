WITH monthly_biz_revenue AS (
    SELECT
        biz.id AS business_id,
        biz.name AS business_name,
        biz.city,
        DATE_TRUNC('month', b.start_time AT TIME ZONE biz.time_zone)::DATE AS revenue_month,
        COUNT(*) AS completed_bookings,
        SUM(s.price) AS monthly_revenue
    FROM bookings b
    JOIN businesses biz ON biz.id = b.business_id
    JOIN services s ON s.id = b.service_id
    WHERE b.status = 'COMPLETED'
    GROUP BY biz.id, biz.name, biz.city, DATE_TRUNC('month', b.start_time AT TIME ZONE biz.time_zone)::DATE
)
SELECT
    business_id,
    business_name,
    city,
    revenue_month,
    completed_bookings,
    monthly_revenue,
    SUM(monthly_revenue) OVER (
        PARTITION BY business_id
        ORDER BY revenue_month
    ) AS cumulative_revenue,
    monthly_revenue - LAG(monthly_revenue) OVER (
        PARTITION BY business_id
        ORDER BY revenue_month
    ) AS mom_revenue_change
FROM monthly_biz_revenue
ORDER BY revenue_month DESC, monthly_revenue DESC
LIMIT 100;
