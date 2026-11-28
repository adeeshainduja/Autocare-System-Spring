# AutoCare Enterprise Management System — Phase 3.2 Architecture Guide

## 1. Overview
Phase 3.2 completes **Vehicle Type Administration**, **Secure Vehicle Type Image Management**, and **Shared Carpet Category Configuration** under `com.autocare.masterdata`.

---

## 2. Entity Relationship Diagram

```mermaid
erDiagram
    VEHICLE_TYPES ||--o{ CARPET_CATEGORY_VEHICLE_TYPE : "configures"
    CARPET_CATEGORIES ||--o{ CARPET_CATEGORY_VEHICLE_TYPE : "assigned to"
    VEHICLE_TYPES ||--o{ VEHICLES : "classifies"

    VEHICLE_TYPES {
        bigint id PK
        varchar name UK
        varchar image
        text description
        boolean enable_carpets
        varchar status "active | inactive"
        bigint version "JPA @Version (V9)"
    }

    CARPET_CATEGORIES {
        bigint id PK
        varchar name UK
        varchar status "active | inactive"
    }

    CARPET_CATEGORY_VEHICLE_TYPE {
        bigint id PK
        bigint vehicle_type_id FK
        bigint carpet_category_id FK
    }
```

---

## 3. Flyway Migrations (`V5`, `V8`, `V9`)
- `V5`: `vehicle_types` table (`name UNIQUE`, `image`, `description`, `enable_carpets`, `status`) + 4 default types (`Sedan / Car`, `SUV / 4x4`, `Van / MPV`, `Motorcycle`).
- `V8`: `carpet_categories` (`name UNIQUE`, idempotent seed for `Front Carpet`, `Rear Carpet`, `Boot Carpet`) and `carpet_category_vehicle_type` (`UNIQUE(vehicle_type_id, carpet_category_id)`, `ON DELETE RESTRICT`).
- `V9`: `vehicle_types.version BIGINT NOT NULL DEFAULT 0` for optimistic locking.

---

## 4. API Contracts & Permission Matrix

| Endpoint | Method | Auth | Purpose |
|---|---|---|---|
| `/api/v1/master-data/vehicle-types` | `GET` | Authenticated | Active-only dropdown lookup (`List<VehicleTypeDto>`) |
| `/api/v1/master-data/vehicle-types/manage` | `GET` | Authenticated | Paginated admin table with `carpetCategoryCount` |
| `/api/v1/master-data/vehicle-types` | `POST` | `ADMIN` | Create Vehicle Type |
| `/api/v1/master-data/vehicle-types/{id}` | `PUT` | `ADMIN` | Update Vehicle Type (checks `expectedVersion`) |
| `/api/v1/master-data/vehicle-types/{id}/status` | `PATCH` | `ADMIN` | Activate / deactivate (`DELETE` blocked with `409`) |
| `/api/v1/master-data/vehicle-types/{id}/image` | `POST` | `ADMIN` | Secure multipart upload (JPG/PNG/WebP, <= 2 MB) |
| `/api/v1/master-data/vehicle-types/{id}/image` | `GET` | Authenticated | Safe image retrieval (`X-Content-Type-Options: nosniff`) |
| `/api/v1/master-data/vehicle-types/{id}/carpet-categories` | `GET` | Authenticated | Reusable future Job Card lookup (active eligible only) |
| `/api/v1/master-data/vehicle-types/{id}/carpet-settings` | `GET` / `PUT` | `ADMIN` | Read / sync `enableCarpets` & category IDs (`expectedVersion`) |
| `/api/v1/master-data/carpet-categories` | `GET` | Authenticated | Active-only category lookup |
| `/api/v1/master-data/carpet-categories/manage` | `GET` | Authenticated | Paginated category management |
| `/api/v1/master-data/carpet-categories` | `POST` | `ADMIN` | Create category (`409` on duplicate) |
| `/api/v1/master-data/carpet-categories/{id}/status` | `PATCH` | `ADMIN` | Activate / deactivate (`DELETE` blocked with `409`) |

---

## 5. Key Design Policies
- **Secure Image Storage:** Magic-byte signature + `ImageIO` decoding (with TwelveMonkeys `imageio-webp` for WebP), dimension/pixel limits (`<= 8192x8192`, `<= 25M` pixels), server-generated UUID keys, temp-to-final atomic publish, and `TransactionSynchronizationManager` after-commit/after-rollback cleanup.
- **Concurrency:** `VehicleType` combines `PESSIMISTIC_WRITE` serialization with `@Version` optimistic locking (`expectedVersion`), returning `HTTP 409 Conflict` on stale-form submissions.
- **Inactive Category Lifecycle:** Already-assigned inactive categories are retained and surfaced as `Inactive (retained)` in the admin edit form until explicitly removed, while new assignments of inactive categories are rejected (`400`) and `GET /carpet-categories` for future Job Cards returns only active categories.
- **Multi-Step React Save Recovery:** If creating a Vehicle Type succeeds and a subsequent carpet-settings or image upload request fails, the modal switches to `edit` mode with the latest server `id` and `version` so retrying never creates a duplicate Vehicle Type.

---

## 6. Test Execution
```powershell
cd backend; .\mvnw.cmd clean test   # Uses isolated autocare_test + temp upload dir
cd frontend; npm test; npm run build
```
