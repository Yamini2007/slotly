# Slotly SQL Reports

Analytical PostgreSQL reports and `EXPLAIN (ANALYZE, BUFFERS)` benchmarks (Phase 6):

- `01_monthly_revenue.sql` — Monthly completed-booking revenue, cumulative total, and month-over-month change per business (CTEs, joins, `GROUP BY`, `SUM`/`LAG` window functions).
- `02_top_services.sql` — Top services by revenue and bookings with per-business revenue share and rank (joins, `GROUP BY`, correlated subquery, `RANK` window function).
- `03_busiest_hours.sql` — Peak booking hours in each business's local time zone (CTE, joins, `GROUP BY`, `AVG` and `DENSE_RANK` window functions).
- `04_repeat_customers.sql` — Repeat customers (`>= 2` non-cancelled visits) above each business's average repeat spend (CTE, joins, `GROUP BY`/`HAVING`, subquery, `ROW_NUMBER` window function).
- `05_cancellation_rate.sql` — Per-business cancellation rates compared against the overall platform cancellation rate (CTE, joins, `GROUP BY`, `FILTER`, subquery, `RANK` window function).
- `seed_large_dataset.sql` — Generates 2,050 users, 50 businesses, 200 services, 350 working-hours rows, and 40,000 non-overlapping bookings in an isolated test database.
- `explain_analyze_results.md` — Recorded `EXPLAIN (ANALYZE, BUFFERS)` plans and timings before and after adding `V5__report_indexes.sql`.

## Running Against an Isolated Benchmark Database

1. Start a temporary PostgreSQL container (separate from your dev database), apply `V1`–`V4` migrations, and run `seed_large_dataset.sql`.
2. Run each `01_*.sql` through `05_*.sql` report with `psql`.
3. Apply `backend/src/main/resources/db/migration/V5__report_indexes.sql` and `ANALYZE` to compare query plans.
