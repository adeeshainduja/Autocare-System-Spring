-- ==============================================================================
-- AutoCare Management System — Database Migration
-- Version: V10
-- Description: Global Supplier Master Data for Inventory Management (Phase 5.1)
-- ==============================================================================

CREATE TABLE IF NOT EXISTS suppliers (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    name VARCHAR(150) NOT NULL,
    registration_number VARCHAR(50) NULL,
    address VARCHAR(500) NULL,
    mobile VARCHAR(30) NULL,
    fax VARCHAR(30) NULL,
    office_phone VARCHAR(30) NULL,
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    version BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT uk_suppliers_name UNIQUE (name),
    INDEX idx_suppliers_active (is_active),
    INDEX idx_suppliers_reg_number (registration_number),
    INDEX idx_suppliers_mobile (mobile)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
