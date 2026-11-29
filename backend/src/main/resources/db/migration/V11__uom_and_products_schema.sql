-- ==============================================================================
-- AutoCare Management System — Database Migration
-- Version: V11
-- Description: Units of Measurement & Global Product Master Data (Phase 5.2)
-- ==============================================================================

-- 1. Units of Measurement (UOM)
CREATE TABLE IF NOT EXISTS units_of_measurement (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    name VARCHAR(100) NOT NULL,
    code VARCHAR(20) NULL,
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT uk_uom_name UNIQUE (name),
    CONSTRAINT uk_uom_code UNIQUE (code),
    INDEX idx_uom_active (is_active)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- Seed initial standard units of measurement idempotently
INSERT IGNORE INTO units_of_measurement (name, code, is_active) VALUES
    ('Bottle', 'BTL', TRUE),
    ('Can', 'CAN', TRUE),
    ('Packet', 'PKT', TRUE),
    ('Item', 'ITM', TRUE),
    ('Loose', 'LSE', TRUE),
    ('Tube', 'TUB', TRUE);

-- 2. Global Product Master Data
CREATE TABLE IF NOT EXISTS products (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    sku VARCHAR(50) NULL,
    name VARCHAR(150) NOT NULL,
    description VARCHAR(1000) NULL,
    uom_id BIGINT NOT NULL,
    preferred_supplier_id BIGINT NULL,
    min_stock DECIMAL(10, 2) NOT NULL DEFAULT 0.00,
    max_stock DECIMAL(10, 2) NULL,
    selling_price DECIMAL(12, 2) NOT NULL DEFAULT 0.00,
    image_path VARCHAR(255) NULL,
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    version BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT uk_products_sku UNIQUE (sku),
    CONSTRAINT fk_products_uom FOREIGN KEY (uom_id) REFERENCES units_of_measurement(id) ON DELETE RESTRICT,
    CONSTRAINT fk_products_supplier FOREIGN KEY (preferred_supplier_id) REFERENCES suppliers(id) ON DELETE SET NULL,
    INDEX idx_products_name (name),
    INDEX idx_products_uom (uom_id),
    INDEX idx_products_supplier (preferred_supplier_id),
    INDEX idx_products_active (is_active)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
