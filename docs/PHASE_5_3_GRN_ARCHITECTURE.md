# Phase 5.3 — Goods Received Notes (GRNs): Purchasing Documents & Draft Workflow

## 1. Scope & Architecture Overview

Phase 5.3 implements the **purchasing-document persistence layer and draft workflow** for Goods Received Notes (GRNs), scoped strictly per active branch (`branch_id`).  
Stock posting (`stock_batches`, `stock_movements`, FIFO valuation, and `PATCH /api/v1/inventory/grns/{id}/confirm`) is intentionally deferred to **Phase 5.4**.

## 2. Database Schema (`V12__goods_received_notes_and_items.sql`)

```mermaid
erDiagram
    branches ||--o{ goods_received_notes : "scopes"
    suppliers ||--o{ goods_received_notes : "supplies"
    users ||--o{ goods_received_notes : "created_by / posted_by"
    goods_received_notes ||--|{ goods_received_note_items : "contains"
    products ||--o{ goods_received_note_items : "references"
    grn_sequences ||--o{ goods_received_notes : "allocates monthly GRN-YYYYMM-XXXX"
```

- **`grn_sequences`**: Stores `(series, current_number)` with `UNIQUE(series)` for atomic monthly numbering.
- **`goods_received_notes`**: Branch-scoped purchasing header with `grn_number` (`UNIQUE`), `branch_id` (`ON DELETE RESTRICT`), `supplier_id` (`ON DELETE RESTRICT`), `supplier_invoice_number`, `received_date`, `status` (`draft` | `confirmed`), `total_amount` (`DECIMAL(12,2)`), `notes`, `invoice_attachment`, `posted_at`, `posted_by`, `created_by`, and `@Version` optimistic locking.
- **`goods_received_note_items`**: Line items with `grn_id` (`ON DELETE CASCADE`), `product_id` (`ON DELETE RESTRICT`), `purchase_quantity`, `free_quantity`, `purchase_unit_price`, `selling_price_snapshot`, and `line_total`.

## 3. Concurrency-Safe Monthly GRN Numbering (`GrnNumberService`)

1. Formats the series `yyyyMM` from `receivedDate` (prefix `GRN-YYYYMM-`).
2. Executes `INSERT IGNORE INTO grn_sequences (series, current_number)` so concurrent first-of-month requests never fail with duplicate-key transaction rollbacks.
3. Acquires a pessimistic write lock (`SELECT ... FOR UPDATE`) on the `grn_sequences` row.
4. Increments `current_number`, verifies uniqueness via `existsByGrnNumber`, and persists the updated counter within the transaction.

## 4. Security, Validation & Financial Integrity

- **Branch Isolation:** `GrnService` resolves the active branch via `BranchContextService.getActiveBranch(...)` for listing and draft creation, and enforces `BranchContextService.canAccessBranch(...)` on detail reads, attachment uploads/downloads, and deletions (`403 Forbidden` across unauthorized branches).
- **UOM Quantity Rules:** `GrnQuantityValidator` enforces whole-number `purchaseQuantity` and `freeQuantity` for discrete UOMs (`Item`, `Packet`, `Piece`, `Unit`, `Box`, `Set`, `Pair`, `Pack`), while allowing 2-decimal fractional quantities for continuous UOMs (`Loose`, `Bottle`, `Can`, `Tube`).
- **Server-Calculated Totals:** `GrnService` computes every `lineTotal` and `totalAmount` using `BigDecimal` (`RoundingMode.HALF_UP`), ignoring any client-supplied totals.
- **Secure Invoice Attachments:** `GrnAttachmentService` and `LocalGrnAttachmentStorage` validate magic bytes + ImageIO decoding for PDF/JPG/PNG up to 4 MB, store files under UUID keys with path-traversal guards, and serve PDFs with `Content-Disposition: attachment` and `X-Content-Type-Options: nosniff`.
- **Admin-Only Draft Deletion:** `DELETE /api/v1/inventory/grns/{id}` requires `ROLE_ADMIN`, verifies branch access, and rejects non-draft GRNs with `409 Conflict`.

## 5. Phase 5.4 Confirmation Contract (Prepared, Not Yet Active)

When **Phase 5.4** is implemented:
1. `PATCH /api/v1/inventory/grns/{id}/confirm` (Admin-only, branch-verified, optimistic-locked via `@Version`) will lock the draft GRN, transition `status` from `draft` to `confirmed`, and set `posted_at` + `posted_by`.
2. For each `GoodsReceivedNoteItem`, `StockService` will create a FIFO `stock_batches` row with `initial_quantity = purchase_quantity + free_quantity`, `remaining_quantity = purchase_quantity + free_quantity`, `unit_cost = (purchase_quantity * purchase_unit_price) / total_qty` (weighted cost per unit including free goods), and append an immutable `stock_movements` audit entry.
