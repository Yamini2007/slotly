# EXPLAIN ANALYZE Benchmark Results (Phase 6)

## Benchmark Environment
- **Database:** Isolated temporary PostgreSQL 16 (`postgres:16-alpine`) container (`slotly_bench`), separate from the application database.
- **Seed Dataset (`sql/seed_large_dataset.sql`):**
  - `users`: 2,050 rows (50 owners, 2,000 customers)
  - `businesses`: 50 rows
  - `services`: 200 rows (400 after re-seed check; 200 active services per run)
  - `working_hours`: 350 rows
  - `bookings`: 40,000 rows (800 non-overlapping slots per business; 72% `COMPLETED`, 8% `CONFIRMED`, 20% `CANCELLED`)
- **Indexes Added (`V5__report_indexes.sql`):**
  - `idx_bookings_status_business_service_start` on `bookings (status, business_id, service_id, start_time)`
  - `idx_bookings_status_business_customer` on `bookings (status, business_id, customer_id) INCLUDE (service_id, start_time)`
  - `idx_bookings_cancelled_business` on `bookings (business_id) WHERE status = 'CANCELLED'`

## Summary Comparison (Before vs. After `V5__report_indexes.sql`)

| Report | Rows Returned | Before Execution Time | After Execution Time | Key Planner Observation |
| --- | --- | --- | --- | --- |
| `01_monthly_revenue.sql` | 100 | 52.364 ms | 36.784 ms | Full-table `COMPLETED` aggregation (72% of 40k rows) uses `Seq Scan on bookings` + `Hash Join` + `GroupAggregate` + `WindowAgg`. |
| `02_top_services.sql` | 50 | 39.211 ms | 34.731 ms | `SubPlan 1` switched from `Bitmap Index Scan on idx_bookings_business_time` (removing 224 rows/business via heap filter) to `Bitmap Index Scan on idx_bookings_status_business_customer` (`Rows Removed by Filter: 0`). |
| `03_busiest_hours.sql` | 100 | 41.036 ms | 31.939 ms | `CONFIRMED`/`COMPLETED` filter matches 80% of rows; `HashAggregate` + dual `WindowAgg` (`AVG`, `DENSE_RANK`). |
| `04_repeat_customers.sql` | 100 | 3113.533 ms | 2962.440 ms | Correlated `SubPlan 2` over the `customer_visits` CTE (`8,000` loops) dominates runtime; outer `CTE` sort spills 3208kB to temp disk. |
| `05_cancellation_rate.sql` | 50 | 25.201 ms | 24.212 ms | Full-table `HashAggregate` + `InitPlan 1` for platform-wide cancellation rate + `WindowAgg` (`RANK`). |

## Notes on Index Selectivity
- Because the 5 analytical reports aggregate across **all 50 businesses** and match **72%–100%** of the `40,000`-row `bookings` table, PostgreSQL's cost-based planner intentionally prefers sequential scans (`572` heap pages) over random index lookups for the outer table scan.
- In `02_top_services.sql`, the per-business correlated `SubPlan 1` (`WHERE b2.business_id = s.business_id AND b2.status = 'COMPLETED'`) selectively reads ~576 rows per business (`1.4%` of the table), so PostgreSQL immediately adopted `idx_bookings_status_business_customer`, eliminating `11,200` filtered heap rows across the 50 loops.

## Captured `EXPLAIN (ANALYZE, BUFFERS)` Highlights

### `02_top_services.sql` — Before `V5__report_indexes.sql`
```text
Planning Time: 4.356 ms
Execution Time: 39.211 ms
SubPlan 1:
  -> Bitmap Heap Scan on bookings b2 (actual time=0.068..0.145 rows=576 loops=50)
       Recheck Cond: (business_id = s.business_id)
       Filter: ((status)::text = 'COMPLETED'::text)
       Rows Removed by Filter: 224
       -> Bitmap Index Scan on idx_bookings_business_time (actual time=0.040..0.040 rows=800 loops=50)
```

### `02_top_services.sql` — After `V5__report_indexes.sql`
```text
Planning Time: 3.804 ms
Execution Time: 34.731 ms
SubPlan 1:
  -> Bitmap Heap Scan on bookings b2 (actual time=0.083..0.164 rows=576 loops=50)
       Recheck Cond: (((status)::text = 'COMPLETED'::text) AND (business_id = s.business_id))
       -> Bitmap Index Scan on idx_bookings_status_business_customer (actual time=0.075..0.075 rows=576 loops=50)
```
