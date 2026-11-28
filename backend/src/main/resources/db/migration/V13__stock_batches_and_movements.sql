-- ==============================================================================
-- AutoCare Management System — Database Migration
-- Version: V13
-- Description: Branch-Scoped Stock Batches & Append-Only Stock Movements (Phase 5.4)
-- ==============================================================================

-- 1. Stock Batches (Branch-Scoped FIFO Inventory Lots)
CREATE TABLE IF NOT EXISTS stock_batches (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    batch_number VARCHAR(64) NOT NULL,
    branch_id BIGINT NOT NULL,
    grn_id BIGINT NOT NULL,
    grn_item_id BIGINT NOT NULL,
    product_id BIGINT NOT NULL,
    supplier_id BIGINT NOT NULL,
    purchase_date DATE NOT NULL,
    supplier_lot_number VARCHAR(100) NULL,
    received_quantity DECIMAL(10, 2) NOT NULL,
    free_quantity DECIMAL(10, 2) NOT NULL DEFAULT 0.00,
    remaining_quantity DECIMAL(10, 2) NOT NULL,
    original_purchase_unit_price DECIMAL(12, 2) NOT NULL,
    inventory_unit_cost DECIMAL(12, 4) NOT NULL,
    selling_price_at_receipt DECIMAL(12, 2) NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'active',
    version BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT uk_stock_batches_number UNIQUE (batch_number),
    CONSTRAINT uk_stock_batches_grn_item UNIQUE (grn_item_id),
    CONSTRAINT fk_stock_batches_branch FOREIGN KEY (branch_id) REFERENCES branches(id) ON DELETE RESTRICT,
    CONSTRAINT fk_stock_batches_grn FOREIGN KEY (grn_id) REFERENCES goods_received_notes(id) ON DELETE RESTRICT,
    CONSTRAINT fk_stock_batches_grn_item FOREIGN KEY (grn_item_id) REFERENCES goods_received_note_items(id) ON DELETE RESTRICT,
    CONSTRAINT fk_stock_batches_product FOREIGN KEY (product_id) REFERENCES products(id) ON DELETE RESTRICT,
    CONSTRAINT fk_stock_batches_supplier FOREIGN KEY (supplier_id) REFERENCES suppliers(id) ON DELETE RESTRICT,
    CONSTRAINT chk_stock_batches_received_nonneg CHECK (received_quantity >= 0),
    CONSTRAINT chk_stock_batches_free_nonneg CHECK (free_quantity >= 0),
    CONSTRAINT chk_stock_batches_remaining_bounds CHECK (remaining_quantity >= 0 AND remaining_quantity <= received_quantity),
    INDEX idx_stock_batches_fifo (branch_id, product_id, status, purchase_date, id),
    INDEX idx_stock_batches_grn (grn_id),
    INDEX idx_stock_batches_supplier (supplier_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 2. Stock Movements (Append-Only Signed Inventory Ledger)
CREATE TABLE IF NOT EXISTS stock_movements (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    branch_id BIGINT NOT NULL,
    product_id BIGINT NOT NULL,
    stock_batch_id BIGINT NULL,
    movement_type VARCHAR(40) NOT NULL,
    quantity DECIMAL(10, 2) NOT NULL,
    unit_cost DECIMAL(12, 4) NOT NULL,
    reference_type VARCHAR(64) NULL,
    reference_id BIGINT NULL,
    reversed_movement_id BIGINT NULL,
    notes VARCHAR(500) NULL,
    created_by BIGINT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT fk_stock_movements_branch FOREIGN KEY (branch_id) REFERENCES branches(id) ON DELETE RESTRICT,
    CONSTRAINT fk_stock_movements_product FOREIGN KEY (product_id) REFERENCES products(id) ON DELETE RESTRICT,
    CONSTRAINT fk_stock_movements_batch FOREIGN KEY (stock_batch_id) REFERENCES stock_batches(id) ON DELETE RESTRICT,
    CONSTRAINT fk_stock_movements_reversed FOREIGN KEY (reversed_movement_id) REFERENCES stock_movements(id) ON DELETE RESTRICT,
    CONSTRAINT fk_stock_movements_created_by FOREIGN KEY (created_by) REFERENCES users(id) ON DELETE SET NULL,
    INDEX idx_stock_movements_branch_product_created (branch_id, product_id, created_at),
    INDEX idx_stock_movements_batch (stock_batch_id),
    INDEX idx_stock_movements_reference (reference_type, reference_id),
    INDEX idx_stock_movements_type (movement_type),
    INDEX idx_stock_movements_reversed (reversed_movement_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
