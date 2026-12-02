# Phase 5.6 — Branch-Scoped Stock Reporting, Low-Stock Alerts & FIFO Valuation

## 1. Architecture & Database Aggregation
- **Zero full-table in-memory loading:** `StockReportRepository` executes native MySQL `GROUP BY` + `HAVING` aggregations joining `products`, `units_of_measurement`, `suppliers`, and branch-scoped active `stock_batches` (`b.branch_id = :branchId AND b.status = 'active' AND b.remaining_quantity > 0`).
- **Low-Stock Alert Rule:** `min_stock > 0 AND available_stock <= min_stock` (`Low Stock`), `available_stock > 0` (`In Stock`), otherwise `Out of Stock`.
- **FIFO Valuation (`BigDecimal`):** Computed in MySQL as `SUM(b.remaining_quantity * b.inventory_unit_cost)` and rounded to 2 decimal places (`RoundingMode.HALF_UP`).

## 2. Role-Based Cost Security & Branch Isolation
- Every endpoint under `/api/v1/inventory/stock-report` resolves the active branch via `BranchContextService` and verifies branch access.
- **Admin:** Receives `totalInventoryValue`, per-product `inventoryValue`, batch `originalPurchaseUnitPrice` / `inventoryUnitCost` / `batchValue`, `GET /{productId}/price-history`, and `GET /export` (UTF-8 BOM CSV with formula-injection neutralization and `X-Content-Type-Options: nosniff`).
- **Non-Admin Staff:** Receives branch stock quantities and low-stock statuses only; all cost/valuation fields are `null`, and `price-history` and `export` return `403 Forbidden`.
