-- ==============================================================================
-- AutoCare Management System — Database Migration
-- Version: V16
-- Description: Vehicle-Type Service Pricing & Job Card Service Lines (Phase 6.2)
-- ==============================================================================

-- 1. Vehicle-Type-Specific Service Pricing & Cost Configuration
CREATE TABLE IF NOT EXISTS service_vehicle_prices (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    service_id BIGINT NOT NULL,
    vehicle_type_id BIGINT NOT NULL,
    service_price DECIMAL(15, 2) NULL,
    service_cost DECIMAL(15, 2) NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT uk_service_vehicle_price UNIQUE (service_id, vehicle_type_id),
    CONSTRAINT fk_svp_service FOREIGN KEY (service_id) REFERENCES services(id) ON DELETE CASCADE,
    CONSTRAINT fk_svp_vehicle_type FOREIGN KEY (vehicle_type_id) REFERENCES vehicle_types(id) ON DELETE CASCADE,
    CONSTRAINT chk_svp_price CHECK (service_price IS NULL OR service_price >= 0),
    CONSTRAINT chk_svp_cost CHECK (service_cost IS NULL OR service_cost >= 0),
    INDEX idx_svp_vehicle_type (vehicle_type_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 2. Job Card Service / Labor Lines (Historical Price & Name Snapshots)
CREATE TABLE IF NOT EXISTS job_card_services (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    job_card_id BIGINT NOT NULL,
    service_id BIGINT NOT NULL,
    service_code VARCHAR(50) NULL,
    service_name VARCHAR(150) NOT NULL,
    unit_price DECIMAL(15, 2) NOT NULL DEFAULT 0.00,
    quantity DECIMAL(10, 2) NOT NULL DEFAULT 1.00,
    line_total DECIMAL(15, 2) NOT NULL DEFAULT 0.00,
    is_price_custom BOOLEAN NOT NULL DEFAULT FALSE,
    is_price_pending BOOLEAN NOT NULL DEFAULT FALSE,
    technician_name VARCHAR(100) NULL,
    notes VARCHAR(500) NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT fk_jcs_job_card FOREIGN KEY (job_card_id) REFERENCES job_cards(id) ON DELETE CASCADE,
    CONSTRAINT fk_jcs_service FOREIGN KEY (service_id) REFERENCES services(id) ON DELETE RESTRICT,
    CONSTRAINT chk_jcs_unit_price CHECK (unit_price >= 0),
    CONSTRAINT chk_jcs_quantity CHECK (quantity > 0),
    CONSTRAINT chk_jcs_line_total CHECK (line_total >= 0),
    INDEX idx_jcs_job_card (job_card_id),
    INDEX idx_jcs_service (service_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
