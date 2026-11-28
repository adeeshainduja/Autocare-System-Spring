# Phase 5.4 — Stock Batches, Atomic GRN Confirmation, Stock Movements & FIFO Inventory Engine

## 1. Schema & Entity Relationship (`V13__stock_batches_and_movements.sql`)

```mermaid
erDiagram
    branches ||--o{ stock_batches : "scopes"
    goods_received_notes ||--o{ stock_batches : "posts"
    goods_received_note_items ||--|| stock_batches : "creates 1:1"
    products ||--o{ stock_batches : "tracks"
    suppliers ||--o{ stock_batches : "supplied_by"
    stock_batches ||--o{ stock_movements : "records"
    stock_movements ||--o{ stock_movements : "reversed_by"
```

- **`stock_batches`**: Branch-scoped FIFO lots (`uk_stock_batches_number`, `uk_stock_batches_grn_item`, `CHECK (remaining_quantity >= 0 AND remaining_quantity <= received_quantity)`, composite FIFO index `(branch_id, product_id, status, purchase_date, id)`).
- **`stock_movements`**: Append-only signed inventory ledger (`+` receipts/reversals, `-` FIFO issues). Foreign keys use `ON DELETE RESTRICT` for `branch_id`, `product_id`, `stock_batch_id`, and `reversed_movement_id`. No public update or delete endpoints exist; production DB users should be granted `SELECT, INSERT` only on `stock_movements`.

## 2. Atomic GRN Confirmation Sequence (`PATCH /api/v1/inventory/grns/{id}/confirm`)

```mermaid
sequenceDiagram
    participant Admin as Admin UI
    participant Ctrl as GrnController
    participant Svc as GrnConfirmationService
    participant DB as MySQL (InnoDB)
    Admin->>Ctrl: PATCH /api/v1/inventory/grns/{id}/confirm (Session + CSRF)
    Ctrl->>Svc: confirmGrn(id, actor, request)
    Svc->>DB: SELECT ... FROM goods_received_notes WHERE id=? FOR UPDATE
    alt status != 'draft'
        Svc-->>Admin: 409 Conflict (already confirmed)
    else status == 'draft'
        loop For each GRN item (id ASC)
            Svc->>DB: INSERT INTO stock_batches (...)
            Svc->>DB: INSERT INTO stock_movements (grn_receipt, +physicalQty)
        end
        Svc->>DB: UPDATE goods_received_notes SET status='confirmed', posted_at=NOW(), posted_by=?
        Svc->>DB: INSERT INTO audit_logs (GRN_CONFIRMED)
        DB-->>Svc: COMMIT
        Svc-->>Admin: 200 OK (GrnDto + created StockBatchDto list)
    end
```

## 3. Unit-Cost Policy & `BigDecimal` Precision
- `physicalQuantity = purchaseQuantity + freeQuantity` (`DECIMAL(10,2)`, `HALF_UP`).
- `lineTotal = purchaseQuantity * purchaseUnitPrice` (`DECIMAL(12,2)`, `HALF_UP`).
- `inventoryUnitCost = lineTotal / physicalQuantity` (`DECIMAL(12,4)`, `RoundingMode.HALF_UP`).
- Free goods dilute the effective per-unit inventory cost while preserving the invoice total (`originalPurchaseUnitPrice` remains `DECIMAL(12,2)`). Zero-cost receipts yield `0.0000` unit cost.

## 4. FIFO Allocation, Branch Isolation & Controlled Reversal
- **`FifoStockService.issueStockFifo`**: Locks eligible `active` batches for `(branch_id, product_id)` ordered by `purchase_date ASC, id ASC` (`PESSIMISTIC_WRITE`). Rejects insufficient branch stock with `409 Conflict` before mutating any row. Never falls back to another branch.
- **`FifoStockService.reverseStockFifo`**: Sorts reversal requests deterministically by `issueMovementId`, locks the original negative issue movement and its `StockBatch`, verifies branch ownership, checks `SUM(reversed) + requested <= originalIssued` and `remaining + requested <= received`, restores batch status to `active`, and appends a positive `issue_reversal` movement.

## 5. Future Integration Contracts (Job Cards & Direct Sales)
- Future **Job Cards** (`movementType = "job_issue"`, `referenceType = "JOB_CARD"`) and **Direct Sales** (`movementType = "fifo_sale"`, `referenceType = "DIRECT_SALE"`) invoke `FifoStockService.issueStockFifo(...)` inside their own `@Transactional` boundary and persist the returned `issueMovementId` values for future cancellation/reversal via `FifoStockService.reverseStockFifo(...)`.

## 6. Verification Commands
- Backend: `cd backend && .\mvnw.cmd clean test`
- Frontend: `cd frontend && npm test && npm run build`
