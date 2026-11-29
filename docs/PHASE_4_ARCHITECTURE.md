# AutoCare Enterprise Management System — Phase 4 Architecture & Operations Guide

## 1. Phase 4 Architecture Overview

Phase 4 implements **Customer, Vehicle, Company Fleet, Credit Account, and Secure Ownership Transfer Management** on top of the Phase 1–3 modular monolith:

- **Backend:** Java 21, Spring Boot 3.3.5, Spring Security (session-based `JSESSIONID` + SPA CSRF), Spring Data JPA / Hibernate 6 (`ddl-auto=validate`, `open-in-view=false`), Flyway (`V1`–`V7`), MySQL 8+.
- **Frontend:** React 18 (JavaScript/JSX), Vite 6, Tailwind CSS, React Router, Axios, Zod.

---

## 2. Entity Relationship Diagram

```mermaid
erDiagram
    CUSTOMERS ||--o{ VEHICLES : "owns"
    CUSTOMERS ||--o| CUSTOMER_CREDIT_ACCOUNTS : "has (company only)"
    VEHICLE_TYPES ||--o{ VEHICLES : "classifies"
    VEHICLES ||--o{ VEHICLE_OWNERSHIP_HISTORIES : "tracks transfers"
    CUSTOMERS ||--o{ VEHICLE_OWNERSHIP_HISTORIES : "previous_customer_id"
    CUSTOMERS ||--o{ VEHICLE_OWNERSHIP_HISTORIES : "new_customer_id"
    USERS ||--o{ VEHICLE_OWNERSHIP_HISTORIES : "transferred_by"

    CUSTOMERS {
        bigint id PK
        varchar customer_type "individual | company"
        varchar customer_name
        varchar company_name
        varchar registration_number
        varchar phone
        varchar status "active | inactive"
    }

    CUSTOMER_CREDIT_ACCOUNTS {
        bigint id PK
        bigint customer_id UK,FK
        decimal credit_limit "15,2"
        int payment_terms_days
        decimal opening_balance "15,2"
        varchar status "active | suspended"
    }

    VEHICLES {
        bigint id PK
        bigint customer_id FK
        bigint vehicle_type_id FK
        varchar vehicle_number
        varchar vehicle_number_normalized UK
        bigint version "JPA @Version"
    }

    VEHICLE_OWNERSHIP_HISTORIES {
        bigint id PK
        bigint vehicle_id FK
        bigint previous_customer_id FK
        bigint new_customer_id FK
        bigint transferred_by FK
        varchar reason
        timestamp transferred_at
    }
```

---

## 3. Vehicle Ownership Transfer Workflow

1. **Lookup & Detection:** When adding a vehicle to a company fleet (`AddCompanyVehicleForm.jsx`), plate lookup (`GET /api/v1/vehicles/search`) normalizes the registration number (`VehicleNumberNormalizer`) and detects if the vehicle already belongs to another customer.
2. **Admin Authorization:** Only `ADMIN` users see the transfer button and can invoke `POST /api/v1/vehicles/{id}/transfer` (`@PreAuthorize("hasRole('ADMIN')")`).
3. **Validation & Optimistic Locking:**
   - Target customer must exist (`404`), be an active `COMPANY` (`400`), and differ from the current owner (`409`).
   - Nonblank `reason` (`1..500` chars) is required (`@NotBlank` + Zod).
   - `expectedCurrentCustomerId` and `expectedVersion` are verified against the DB row; mismatches or concurrent Hibernate `@Version` conflicts return `HTTP 409 Conflict`.
4. **Atomic Persistence:** Within a single `TransactionTemplate` transaction, `VehicleTransferService` updates `vehicles.customer_id`, inserts an `@Immutable` `VehicleOwnershipHistory` record, and writes a `VEHICLE_OWNERSHIP_TRANSFERRED` audit log.
5. **History Access:** `GET /api/v1/vehicles/{id}/ownership-history` is restricted to `ADMIN` and paginated (`Pageable`, indexed on `(vehicle_id, transferred_at)`).

---

## 4. Security & Permission Matrix

| Operation | Admin | Staff | Anonymous |
|---|---|---|---|
| List / View Customers & Companies | Allow | Allow (credit redacted) | Deny (`401`) |
| Register / Edit Customer or Company Profile | Allow | Allow | Deny (`401`) |
| View / Initialize / Update Credit Account | Allow | Deny (`403`) | Deny (`401`) |
| Set Non-Zero Credit Limit on Company Create | Allow | Deny (`403`) | Deny (`401`) |
| Register / Search / Edit Vehicle (`expectedVersion` required) | Allow | Allow | Deny (`401`) |
| Transfer Vehicle Ownership (`POST /vehicles/{id}/transfer`) | Allow | Deny (`403`) | Deny (`401`) |
| View Ownership Transfer History (`GET /vehicles/{id}/ownership-history`) | Allow | Deny (`403`) | Deny (`401`) |

- All state-changing endpoints require valid session authentication and `X-XSRF-TOKEN` CSRF header (`403` if missing).
- Mass assignment is prevented via strict Java `record` DTOs (`UpdateVehicleRequest` omits `customerId`; `UpdateCompanyRequest` omits credit fields).

---

## 5. Flyway Migrations (`V1`–`V7`)

- `V1__init.sql` – Baseline initialization.
- `V2__security_and_branch_schema.sql` – `users`, `branches`, `user_branches`, `activity_logs`.
- `V3__master_data_services.sql` – `services` master catalog.
- `V4__customers_schema.sql` – Shared `customers` table (`individual` & `company`) and search indexes.
- `V5__vehicles_and_vehicle_types_schema.sql` – `vehicle_types` (with default active seed rows) and `vehicles` (`uk_vehicles_number_normalized`, `ON DELETE RESTRICT` FKs).
- `V6__customer_credit_accounts.sql` – `customer_credit_accounts` (1:1 `UNIQUE(customer_id)`, `DECIMAL(15,2)`).
- `V7__vehicle_ownership_transfers.sql` – `vehicles.version` column and `vehicle_ownership_histories` table (`ON DELETE RESTRICT` FKs + indexes).

---

## 6. Local Development & Test Execution

### Environment Variables (Never commit `.env` or secrets)
- **Runtime DB:** `DB_HOST`, `DB_PORT`, `DB_NAME` (default `autocare_dev`), `DB_USER`, `DB_PASSWORD`, `ALLOWED_ORIGINS`.
- **Isolated Test DB (`backend/src/test/resources/application.yml`):** `TEST_DB_NAME` (default `autocare_test`), `TEST_DB_USER`, `TEST_DB_PASSWORD`. Tests never touch `autocare_dev`.

### Running Tests & Build
```powershell
# Backend integration & concurrency tests (uses autocare_test)
cd backend
.\mvnw.cmd clean test

# Frontend unit/component tests & production build
cd frontend
npm test
npm run build
```

---

## 7. Known Limitations & Future Dependencies
1. **Zero-Credit-Limit Policy:** Non-admin users can only create companies with `0.00` credit limit; actual credit spending, invoice settlement, and balance checks are deferred to the **Billing** phase.
2. **In-Memory Phone Locking:** `CustomerService` uses `ConcurrentHashMap<String, Object>` for individual phone deduplication, which is sufficient for single-instance deployment; horizontal scaling would require migrating it to `AdvisoryLockService` (`MySQL GET_LOCK`).
3. **Database-Level Immutability:** `@Immutable` prevents Hibernate updates/deletes on `vehicle_ownership_histories`, and `ON DELETE RESTRICT` prevents cascading deletes, but production deployments should also restrict the runtime MySQL user from `UPDATE`/`DELETE` on audit/history tables (separating migration credentials from runtime credentials).
4. **Incomplete Phase 3.2 Dependencies (Required before Phase 5 Job Cards):**
   - Vehicle Type Admin CRUD
   - Secure Vehicle Type image uploads
   - Carpet Category Management
