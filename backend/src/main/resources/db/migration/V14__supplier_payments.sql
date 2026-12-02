-- ==============================================================================
-- AutoCare Management System — Database Migration
-- Version: V14
-- Description: Branch-Scoped Supplier Payments & Monthly Sequence (Phase 5.5)
-- ==============================================================================

-- 1. Concurrency-safe Monthly Supplier Payment Sequence Table
CREATE TABLE IF NOT EXISTS supplier_payment_sequences (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    series VARCHAR(20) NOT NULL COMMENT 'YearMonth series e.g. 202612',
    current_number INT UNSIGNED NOT NULL DEFAULT 0,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT uk_spay_sequences_series UNIQUE (series)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 2. Supplier Payments (Accounts Payable Ledger)
CREATE TABLE IF NOT EXISTS supplier_payments (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    payment_number VARCHAR(32) NOT NULL,
    branch_id BIGINT NOT NULL,
    supplier_id BIGINT NOT NULL,
    grn_id BIGINT NOT NULL,
    payment_date DATE NOT NULL,
    amount DECIMAL(12, 2) NOT NULL,
    payment_method VARCHAR(30) NOT NULL,
    reference_number VARCHAR(100) NULL,
    notes VARCHAR(1000) NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'completed',
    reversed_at TIMESTAMP NULL,
    reversed_by BIGINT NULL,
    reversal_reason VARCHAR(500) NULL,
    created_by BIGINT NULL,
    version BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT uk_supplier_payments_number UNIQUE (payment_number),
    CONSTRAINT fk_spay_branch FOREIGN KEY (branch_id) REFERENCES branches(id) ON DELETE RESTRICT,
    CONSTRAINT fk_spay_supplier FOREIGN KEY (supplier_id) REFERENCES suppliers(id) ON DELETE RESTRICT,
    CONSTRAINT fk_spay_grn FOREIGN KEY (grn_id) REFERENCES goods_received_notes(id) ON DELETE RESTRICT,
    CONSTRAINT fk_spay_reversed_by FOREIGN KEY (reversed_by) REFERENCES users(id) ON DELETE SET NULL,
    CONSTRAINT fk_spay_created_by FOREIGN KEY (created_by) REFERENCES users(id) ON DELETE SET NULL,
    CONSTRAINT chk_supplier_payments_amount_pos CHECK (amount > 0),
    INDEX idx_spay_branch_date (branch_id, payment_date),
    INDEX idx_spay_grn_status (grn_id, status),
    INDEX idx_spay_supplier_branch (supplier_id, branch_id, status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
