-- ==============================================================================
-- AutoCare Management System — Database Migration
-- Version: V12
-- Description: Goods Received Notes (GRNs), Line Items, and Monthly Sequence Table (Phase 5.3)
-- ==============================================================================

-- 1. Concurrency-safe Monthly GRN Sequence Table
CREATE TABLE IF NOT EXISTS grn_sequences (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    series VARCHAR(20) NOT NULL COMMENT 'YearMonth series e.g. 202611',
    current_number INT UNSIGNED NOT NULL DEFAULT 0,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT uk_grn_sequences_series UNIQUE (series)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 2. Goods Received Notes (Purchasing Document Header)
CREATE TABLE IF NOT EXISTS goods_received_notes (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    grn_number VARCHAR(32) NOT NULL,
    branch_id BIGINT NOT NULL,
    supplier_id BIGINT NOT NULL,
    supplier_invoice_number VARCHAR(100) NULL,
    received_date DATE NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'draft',
    total_amount DECIMAL(12, 2) NOT NULL DEFAULT 0.00,
    notes VARCHAR(1000) NULL,
    invoice_attachment VARCHAR(255) NULL,
    posted_at TIMESTAMP NULL,
    posted_by BIGINT NULL,
    created_by BIGINT NULL,
    version BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT uk_grn_number UNIQUE (grn_number),
    CONSTRAINT fk_grn_branch FOREIGN KEY (branch_id) REFERENCES branches(id) ON DELETE RESTRICT,
    CONSTRAINT fk_grn_supplier FOREIGN KEY (supplier_id) REFERENCES suppliers(id) ON DELETE RESTRICT,
    CONSTRAINT fk_grn_posted_by FOREIGN KEY (posted_by) REFERENCES users(id) ON DELETE SET NULL,
    CONSTRAINT fk_grn_created_by FOREIGN KEY (created_by) REFERENCES users(id) ON DELETE SET NULL,
    INDEX idx_grn_branch_status_date (branch_id, status, received_date),
    INDEX idx_grn_supplier (supplier_id),
    INDEX idx_grn_received_date (received_date)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 3. Goods Received Note Line Items
CREATE TABLE IF NOT EXISTS goods_received_note_items (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    grn_id BIGINT NOT NULL,
    product_id BIGINT NOT NULL,
    purchase_quantity DECIMAL(10, 2) NOT NULL,
    free_quantity DECIMAL(10, 2) NOT NULL DEFAULT 0.00,
    purchase_unit_price DECIMAL(12, 2) NOT NULL,
    selling_price_snapshot DECIMAL(12, 2) NULL,
    line_total DECIMAL(12, 2) NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT fk_grn_items_grn FOREIGN KEY (grn_id) REFERENCES goods_received_notes(id) ON DELETE CASCADE,
    CONSTRAINT fk_grn_items_product FOREIGN KEY (product_id) REFERENCES products(id) ON DELETE RESTRICT,
    INDEX idx_grn_items_grn (grn_id),
    INDEX idx_grn_items_product (product_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
