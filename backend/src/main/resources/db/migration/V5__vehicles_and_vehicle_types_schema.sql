-- ==============================================================================
-- AutoCare Management System — Database Migration
-- Version: V5
-- Description: Vehicle Types (Master Data prerequisite) & Vehicles Registry
-- ==============================================================================

-- 1. Ensure vehicle_types table exists (if Section 3.2 was not yet migrated)
CREATE TABLE IF NOT EXISTS vehicle_types (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    name VARCHAR(150) NOT NULL UNIQUE,
    image VARCHAR(255) NULL,
    description TEXT NULL,
    enable_carpets BOOLEAN NOT NULL DEFAULT FALSE,
    status VARCHAR(20) NOT NULL DEFAULT 'active',
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    INDEX idx_vehicle_types_status (status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- Seed default active vehicle types if table is empty
INSERT INTO vehicle_types (name, description, enable_carpets, status)
SELECT 'Sedan / Car', 'Standard passenger cars and sedans', TRUE, 'active'
WHERE NOT EXISTS (SELECT 1 FROM vehicle_types);

INSERT INTO vehicle_types (name, description, enable_carpets, status)
SELECT 'SUV / 4x4', 'Sport utility and off-road vehicles', TRUE, 'active'
WHERE NOT EXISTS (SELECT 1 FROM vehicle_types WHERE name = 'SUV / 4x4')
  AND (SELECT COUNT(*) FROM vehicle_types) = 1;

INSERT INTO vehicle_types (name, description, enable_carpets, status)
SELECT 'Van / MPV', 'Passenger vans and multi-purpose vehicles', TRUE, 'active'
WHERE NOT EXISTS (SELECT 1 FROM vehicle_types WHERE name = 'Van / MPV')
  AND (SELECT COUNT(*) FROM vehicle_types) = 2;

INSERT INTO vehicle_types (name, description, enable_carpets, status)
SELECT 'Motorcycle', 'Two-wheeler motorcycles and scooters', FALSE, 'active'
WHERE NOT EXISTS (SELECT 1 FROM vehicle_types WHERE name = 'Motorcycle')
  AND (SELECT COUNT(*) FROM vehicle_types) = 3;

-- 2. Vehicles Registry Table
CREATE TABLE IF NOT EXISTS vehicles (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    customer_id BIGINT NOT NULL,
    vehicle_type_id BIGINT NOT NULL,
    vehicle_number VARCHAR(50) NOT NULL,
    vehicle_number_normalized VARCHAR(50) NOT NULL,
    make_model VARCHAR(100) NULL,
    brand VARCHAR(100) NULL,
    model VARCHAR(100) NULL,
    year_of_manufacture VARCHAR(10) NULL,
    color VARCHAR(50) NULL,
    chassis_number VARCHAR(100) NULL,
    engine_number VARCHAR(100) NULL,
    driver_name VARCHAR(150) NULL,
    driver_mobile VARCHAR(50) NULL,
    current_mileage INT NOT NULL DEFAULT 0,
    next_service_mileage INT NULL,
    notes TEXT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT uk_vehicles_number_normalized UNIQUE (vehicle_number_normalized),
    CONSTRAINT fk_vehicles_customer FOREIGN KEY (customer_id) REFERENCES customers(id) ON DELETE RESTRICT,
    CONSTRAINT fk_vehicles_vehicle_type FOREIGN KEY (vehicle_type_id) REFERENCES vehicle_types(id) ON DELETE RESTRICT,
    INDEX idx_vehicles_customer (customer_id),
    INDEX idx_vehicles_type (vehicle_type_id),
    INDEX idx_vehicles_number (vehicle_number)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
