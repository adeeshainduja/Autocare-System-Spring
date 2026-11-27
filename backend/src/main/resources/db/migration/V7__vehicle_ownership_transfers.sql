-- ==============================================================================
-- AutoCare Management System — Database Migration
-- Version: V7
-- Description: Optimistic Locking on Vehicles & Immutable Ownership History
-- ==============================================================================

-- 1. Add optimistic lock version column to vehicles (safe default 0 for existing rows)
ALTER TABLE vehicles
    ADD COLUMN version BIGINT NOT NULL DEFAULT 0 AFTER notes;

-- 2. Immutable Vehicle Ownership Transfer History Table
CREATE TABLE IF NOT EXISTS vehicle_ownership_histories (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    vehicle_id BIGINT NOT NULL,
    previous_customer_id BIGINT NOT NULL,
    new_customer_id BIGINT NOT NULL,
    transferred_by BIGINT NOT NULL,
    reason VARCHAR(500) NULL,
    ip_address VARCHAR(45) NULL,
    transferred_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_veh_history_vehicle FOREIGN KEY (vehicle_id) REFERENCES vehicles(id) ON DELETE RESTRICT,
    CONSTRAINT fk_veh_history_prev_customer FOREIGN KEY (previous_customer_id) REFERENCES customers(id) ON DELETE RESTRICT,
    CONSTRAINT fk_veh_history_new_customer FOREIGN KEY (new_customer_id) REFERENCES customers(id) ON DELETE RESTRICT,
    CONSTRAINT fk_veh_history_actor FOREIGN KEY (transferred_by) REFERENCES users(id) ON DELETE RESTRICT,
    INDEX idx_veh_history_vehicle (vehicle_id, transferred_at),
    INDEX idx_veh_history_prev_customer (previous_customer_id),
    INDEX idx_veh_history_new_customer (new_customer_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
