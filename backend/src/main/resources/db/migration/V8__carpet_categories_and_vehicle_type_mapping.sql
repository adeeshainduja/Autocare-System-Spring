-- ==============================================================================
-- AutoCare Management System — Database Migration
-- Version: V8
-- Description: Shared Carpet Categories & Vehicle Type Carpet Associations
-- ==============================================================================

-- 1. Shared Carpet Categories table
CREATE TABLE IF NOT EXISTS carpet_categories (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    name VARCHAR(100) NOT NULL UNIQUE,
    status VARCHAR(20) NOT NULL DEFAULT 'active',
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    INDEX idx_carpet_categories_status (status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- Seed default carpet categories idempotently without duplicating existing rows
INSERT IGNORE INTO carpet_categories (name, status) VALUES
    ('Front Carpet', 'active'),
    ('Rear Carpet', 'active'),
    ('Boot Carpet', 'active');

-- 2. Join table associating Vehicle Types with applicable Carpet Categories
-- Uses ON DELETE RESTRICT to prevent accidental destruction of shared master-data history
CREATE TABLE IF NOT EXISTS carpet_category_vehicle_type (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    vehicle_type_id BIGINT NOT NULL,
    carpet_category_id BIGINT NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT uk_vtype_carpet_cat UNIQUE (vehicle_type_id, carpet_category_id),
    CONSTRAINT fk_ccvt_vehicle_type FOREIGN KEY (vehicle_type_id) REFERENCES vehicle_types(id) ON DELETE RESTRICT,
    CONSTRAINT fk_ccvt_carpet_category FOREIGN KEY (carpet_category_id) REFERENCES carpet_categories(id) ON DELETE RESTRICT,
    INDEX idx_ccvt_carpet_category (carpet_category_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
