# AutoCare Enterprise Management System — Architecture Document

## 1. System Overview

AutoCare Enterprise Management System is designed as a **Modular Monolithic Architecture** migrating an existing legacy Laravel application to a modern enterprise stack:
- **Backend**: Spring Boot 3.3.5, Java 21, Spring Security, Spring Data JPA, Hibernate 6, MySQL 8+, Flyway, Maven.
- **Frontend**: React 18 (JavaScript / JSX), Vite 6, Tailwind CSS, React Router 7, Axios.

### Why Modular Monolith Over Microservices?
- **Operational Simplicity**: Avoids distributed network latency, two-phase commits, and premature DevOps complexity (Kafka, Kubernetes, service meshes).
- **Clear Domain Boundaries**: Business modules are structured by features and packages (`security`, `health`, `customer`, `inventory`, `billing`, etc.) with explicit service interfaces and DTOs.
- **Scalability Path**: A clean modular monolith can scale vertically or horizontally behind a load balancer with shared session store (e.g., Spring Session with Redis) when traffic demands it.

---

## 2. Security Architecture

### A. Authentication & Session Strategy
- **Session-Based Authentication Foundation**: Designed to use secure, stateful server sessions stored via `JSESSIONID` cookies with `HttpOnly`, `SameSite=Lax/Strict`, and `Secure` attributes enabled in production.
- **Token Storage Policy**: Client-side storage (`localStorage` / `sessionStorage`) is strictly forbidden for authentication tokens to eliminate XSS token theft.
- **JSON Error Handling**: Unauthenticated requests to protected endpoints return `HTTP 401 Unauthorized` with a standardized JSON `ErrorResponse` envelope via `RestAuthenticationEntryPoint`, avoiding legacy HTML login redirects.
- **Access Control**: Forbidden access returns `HTTP 403 Forbidden` JSON via `RestAccessDeniedHandler`.

### B. CSRF Protection for Single-Page Applications (SPA)
- **Token Repository**: Configured using `CookieCsrfTokenRepository.withHttpOnlyFalse()`. This allows JavaScript (Axios) to read the `XSRF-TOKEN` cookie while the session cookie remains protected (`HttpOnly`).
- **SPA CSRF Handler**: Utilizes `SpaCsrfTokenRequestHandler` to provide BREACH defense while resolving client request headers (`X-XSRF-TOKEN`).
- **Deferred Token Filter**: `CsrfCookieFilter` guarantees that the deferred CSRF token is evaluated and the `XSRF-TOKEN` cookie is set on every initial response.
- **Public Exemptions**: Public, read-only endpoints like `GET /api/v1/health` are exempt from CSRF validation.

### C. Network & CORS Strategy
- **Same-Origin Development Proxy**: The Vite development server proxies `/api` traffic directly to `http://localhost:8080`, preserving same-origin cookie semantics during development without requiring permissive wildcard CORS headers.
- **Production CORS**: Strict origin whitelist configured via `ALLOWED_ORIGINS` environment variable.

---

## 3. Database Architecture & Persistence

- **Dedicated Development Database**: Uses isolated `autocare_dev` schema. Production or legacy databases are never referenced.
- **Connection Pooling**: Managed via HikariCP (`maximum-pool-size=10`, `minimum-idle=5`, `connection-timeout=20000ms`, `max-lifetime=1200000ms`).
- **Schema Safety**: `spring.jpa.hibernate.ddl-auto=validate` prevents Hibernate from creating, dropping, or altering tables at runtime.
- **Versioned Migrations**: Controlled using Flyway (`src/main/resources/db/migration/`). All schema evolutions are scripted, reproducible, and tracked in `flyway_schema_history`.
- **Open Session in View (OSIV)**: Explicitly disabled (`spring.jpa.open-in-view=false`) to enforce explicit transactional boundaries in service layers and eliminate lazy initialization leaks in web layers.

---

## 4. Frontend Architecture

- **Component Layering**:
  - `components/common/`: Reusable primitive components (e.g., `ApiStatusBadge`).
  - `components/layout/`: Global layout components (`Navbar`, `Footer`).
  - `pages/`: Route-level views (`LandingPage`).
  - `services/`: Axios HTTP client configured with credentials and CSRF interceptors.
  - `hooks/`: Reactive state hooks (`useHealthCheck`).
- **Design System**: Tailored corporate color palette matching the AutoCare identity:
  - Top Navigation: Deep Navy (`#0B1849`)
  - Background: Neutral Workspace Canvas (`#F6F7F9`)
  - Text: Charcoal (`#4A4A4A`)
  - Accents: Royal Blue (`#2563EB`) and Emerald (`#10B981`)

---

## 5. Enterprise Roadmap

- **Phase 1 (Complete)**: Full-Stack Project Foundation, Security Baseline, Database Migration Baseline, Public Health Endpoint, React Client with Vite Proxy.
- **Phase 2**: Authentication & Multi-Branch Management (Secure Login, Session Lifecycle, RBAC, Branch Isolation).
- **Phase 3**: Customer & Vehicle Management (Master profiles, service history).
- **Phase 4**: Job Card Operations (Work order scheduling, mechanic assignments, status transitions).
- **Phase 5**: Inventory & FIFO Stock Management (GRN processing, batch valuation, stock alerts).
- **Phase 6**: Billing, Invoicing & Split Payments.
- **Phase 7**: Payroll, Employee Commission Tracking & Master Analytics Reporting.
