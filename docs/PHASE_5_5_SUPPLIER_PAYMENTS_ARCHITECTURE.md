# Phase 5.5 — Supplier Payments & Accounts Payable Integrity

## 1. Schema & Entity Relationship (`V14__supplier_payments.sql`)

```mermaid
erDiagram
    branches ||--o{ supplier_payments : "scopes"
    suppliers ||--o{ supplier_payments : "receives"
    goods_received_notes ||--o{ supplier_payments : "settled_by"
    supplier_payment_sequences ||--o{ supplier_payments : "allocates monthly SPAY-YYYYMM-XXXX"
```

- **`supplier_payment_sequences`**: Monthly atomic counter `(series, current_number)` for `SPAY-YYYYMM-XXXX`.
- **`supplier_payments`**: Branch-scoped Accounts Payable ledger (`payment_number` unique, `branch_id`, `supplier_id`, `grn_id`, `payment_date`, `amount DECIMAL(12,2)` with `CHECK (amount > 0)`, `payment_method`, `reference_number`, `status` `'completed' | 'reversed'`, `reversed_at`, `reversed_by`, `reversal_reason`, `version`).

## 2. Concurrency-Safe Payment Recording & Overpayment Prevention
1. `POST /api/v1/inventory/grns/{grnId}/payments` (`@PreAuthorize("hasRole('ADMIN')")` + CSRF).
2. `SupplierPaymentService.recordPayment` locks the target GRN via `GoodsReceivedNoteRepository.findByIdWithDetailsForUpdate` (`PESSIMISTIC_WRITE`), preventing concurrent payments from both passing the outstanding check.
3. Verifies `status == 'confirmed'` (`409 Conflict` if draft) and `branch_id` matches the authorized branch.
4. Computes `paidAmount = SUM(completed payments)` and `outstanding = totalAmount - paidAmount` using `BigDecimal` (`scale=2, HALF_UP`), rejecting zero-outstanding or overpayments with `409 Conflict`.
5. Generates `SPAY-YYYYMM-XXXX` via `SupplierPaymentNumberService` (`GET_LOCK`/`RELEASE_LOCK` + `INSERT IGNORE` + `FOR UPDATE`), persists the payment, and logs `SUPPLIER_PAYMENT_RECORDED`.

## 3. Controlled Reversal & Auditability
- `POST /api/v1/inventory/supplier-payments/{id}/reverse` (`@PreAuthorize("hasRole('ADMIN')")` + CSRF).
- Locks the payment row (`PESSIMISTIC_WRITE`), verifies branch access, rejects already-reversed payments (`409 Conflict`), marks `status = 'reversed'` with `reversed_at`, `reversed_by`, and `reversal_reason`, and logs `SUPPLIER_PAYMENT_REVERSED`.
- Payment rows are never deleted; reversed payments remain visible in the ledger and restore the GRN's `outstandingAmount`.
