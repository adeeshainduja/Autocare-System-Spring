-- ==============================================================================
-- AutoCare Management System — Database Migration
-- Version: V15
-- Description: Workshop Job Cards, Monthly Sequence & Carpet Intake Snapshots (Phase 6.1)
-- ==============================================================================

-- 1. Concurrency-safe Monthly Job Card Sequence Table
CREATE TABLE IF NOT EXISTS job_card_sequences (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    series VARCHAR(20) NOT NULL COMMENT 'YearMonth series e.g. 202612',
    current_number INT UNSIGNED NOT NULL DEFAULT 0,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT uk_job_card_sequences_series UNIQUE (series)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 2. Branch-Scoped Job Cards
CREATE TABLE IF NOT EXISTS job_cards (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    job_number VARCHAR(32) NOT NULL,
    branch_id BIGINT NOT NULL,
    job_date DATE NOT NULL,
    customer_id BIGINT NOT NULL,
    vehicle_id BIGINT NOT NULL,
    vehicle_type_id BIGINT NOT NULL,
    current_mileage INT UNSIGNED NOT NULL DEFAULT 0,
    next_service_mileage INT UNSIGNED NULL,
    status VARCHAR(30) NOT NULL DEFAULT 'pending',
    assigned_to BIGINT NULL,
    driver_name VARCHAR(150) NULL,
    driver_mobile VARCHAR(50) NULL,
    service_total DECIMAL(15, 2) NOT NULL DEFAULT 0.00,
    product_total DECIMAL(15, 2) NOT NULL DEFAULT 0.00,
    discount_amount DECIMAL(15, 2) NOT NULL DEFAULT 0.00,
    tax_amount DECIMAL(15, 2) NOT NULL DEFAULT 0.00,
    grand_total DECIMAL(15, 2) NOT NULL DEFAULT 0.00,
    customer_notes VARCHAR(1000) NULL,
    service_notes VARCHAR(1000) NULL,
    cancellation_reason VARCHAR(500) NULL,
    cancelled_by BIGINT NULL,
    cancelled_at TIMESTAMP NULL,
    started_at TIMESTAMP NULL,
    completed_at TIMESTAMP NULL,
    delivered_at TIMESTAMP NULL,
    created_by BIGINT NULL,
    completed_by BIGINT NULL,
    version BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT uk_job_cards_number UNIQUE (job_number),
    CONSTRAINT fk_job_cards_branch FOREIGN KEY (branch_id) REFERENCES branches(id) ON DELETE RESTRICT,
    CONSTRAINT fk_job_cards_customer FOREIGN KEY (customer_id) REFERENCES customers(id) ON DELETE RESTRICT,
    CONSTRAINT fk_job_cards_vehicle FOREIGN KEY (vehicle_id) REFERENCES vehicles(id) ON DELETE RESTRICT,
    CONSTRAINT fk_job_cards_vehicle_type FOREIGN KEY (vehicle_type_id) REFERENCES vehicle_types(id) ON DELETE RESTRICT,
    CONSTRAINT fk_job_cards_assigned_to FOREIGN KEY (assigned_to) REFERENCES users(id) ON DELETE SET NULL,
    CONSTRAINT fk_job_cards_cancelled_by FOREIGN KEY (cancelled_by) REFERENCES users(id) ON DELETE SET NULL,
    CONSTRAINT fk_job_cards_created_by FOREIGN KEY (created_by) REFERENCES users(id) ON DELETE SET NULL,
    CONSTRAINT fk_job_cards_completed_by FOREIGN KEY (completed_by) REFERENCES users(id) ON DELETE SET NULL,
    INDEX idx_job_cards_branch_status_date (branch_id, status, job_date),
    INDEX idx_job_cards_vehicle (vehicle_id),
    INDEX idx_job_cards_customer (customer_id),
    INDEX idx_job_cards_assigned (assigned_to)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 3. Visit-Specific Carpet Tracking Snapshots
CREATE TABLE IF NOT EXISTS job_card_carpets (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    job_card_id BIGINT NOT NULL,
    carpet_category_id BIGINT NULL,
    category_name VARCHAR(100) NOT NULL,
    quantity INT UNSIGNED NOT NULL DEFAULT 1,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT fk_job_card_carpets_job FOREIGN KEY (job_card_id) REFERENCES job_cards(id) ON DELETE CASCADE,
    CONSTRAINT fk_job_card_carpets_cat FOREIGN KEY (carpet_category_id) REFERENCES carpet_categories(id) ON DELETE SET NULL,
    CONSTRAINT uk_job_card_carpet_cat UNIQUE (job_card_id, carpet_category_id),
    CONSTRAINT chk_job_card_carpets_qty CHECK (quantity >= 1),
    INDEX idx_job_card_carpets_job (job_card_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
