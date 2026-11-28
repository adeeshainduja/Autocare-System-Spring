-- ==============================================================================
-- AutoCare Management System — Database Migration
-- Version: V9
-- Description: Optimistic Locking Version Column on Vehicle Types
-- ==============================================================================

ALTER TABLE vehicle_types
    ADD COLUMN version BIGINT NOT NULL DEFAULT 0 AFTER status;
