# Phase 6.1 — Workshop Job Card Foundation, Intake, Carpet Tracking & State Machine

## 1. Schema (`V15__job_cards_and_carpets.sql`)
- **`job_card_sequences`**: Monthly sequence table (`JOB-YYYYMM-XXXX`) protected by MySQL `GET_LOCK`/`RELEASE_LOCK`, `INSERT IGNORE`, and `SELECT ... FOR UPDATE`.
- **`job_cards`**: Branch-scoped (`branch_id` FK `ON DELETE RESTRICT`), captures `customer_id`, `vehicle_id`, `vehicle_type_id` snapshots at intake, mileage, technician (`assigned_to`), driver info, financial totals (`DECIMAL(15,2)` initialized to `0.00`), timestamps (`started_at`, `completed_at`, `delivered_at`, `cancelled_at`), and `@Version`.
- **`job_card_carpets`**: Visit-specific carpet tracking snapshots (`category_name`, `quantity >= 1`) preserving historical names even if `CarpetCategory` changes later.

## 2. Lifecycle State Machine (`JobCardService`)
- `pending` -> `in_progress` (`start_work`)
- `pending | in_progress` -> `completed` (`complete_job`)
- `completed` -> `delivered` (`mark_delivered`)
- `pending | in_progress | completed` -> `cancelled` (`POST /cancel`, **Admin-only**, requires `cancellationReason`)
- Every transition locks the row with `PESSIMISTIC_WRITE` and checks `expectedVersion` (`409 Conflict` on stale/invalid transitions).
