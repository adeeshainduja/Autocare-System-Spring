# AutoCare Enterprise Management System

[![Java](https://img.shields.io/badge/Java-21-orange.svg)](https://www.oracle.com/java/)
[![Spring Boot](https://img.shields.io/badge/Spring%20Boot-3.3.5-brightgreen.svg)](https://spring.io/projects/spring-boot)
[![React](https://img.shields.io/badge/React-18-blue.svg)](https://react.dev/)
[![Tailwind CSS](https://img.shields.io/badge/TailwindCSS-3.4-38B2AC.svg)](https://tailwindcss.com/)
[![MySQL](https://img.shields.io/badge/MySQL-8%2B-blue.svg)](https://www.mysql.com/)

AutoCare is an enterprise auto service and workshop management system migrating from a legacy Laravel architecture to a robust, scalable **Spring Boot + React (JavaScript) + MySQL** modular monolith.

This repository represents **Phase 1: Project Foundation & Security Baseline**.

---

## 1. Technology Stack

### Backend
- **Language**: Java 21 LTS
- **Framework**: Spring Boot 3.3.5
- **Security**: Spring Security 6 (SecurityFilterChain, CSRF protection, JSON 401/403 handlers)
- **Persistence**: Spring Data JPA, Hibernate 6, HikariCP
- **Database Migrations**: Flyway
- **Database**: MySQL 8+ / MariaDB
- **Build Tool**: Maven 3.9+ (with Maven Wrapper `mvnw`)
- **Testing**: JUnit 5, MockMvc, Spring Boot Test, Spring Security Test

### Frontend
- **Library**: React 18 (JavaScript & JSX)
- **Build Tool**: Vite 6
- **Styling**: Tailwind CSS
- **Routing**: React Router 7
- **HTTP Client**: Axios (configured with credentials and CSRF support)
- **Icons**: Lucide React

---

## 2. Directory Structure

```text
Autocare/
├── .env.example               # Root configuration template
├── .gitignore                 # Monorepo git ignore rules
├── ARCHITECTURE.md            # Enterprise architecture & security document
├── README.md                  # Project setup and documentation
├── backend/                   # Spring Boot modular monolithic service
│   ├── .mvn/                  # Maven wrapper configuration
│   ├── mvnw                   # Unix Maven wrapper
│   ├── mvnw.cmd               # Windows Maven wrapper
│   ├── pom.xml                # Backend dependencies and build configuration
│   └── src/
│       ├── main/
│       │   ├── java/com/autocare/
│       │   │   ├── AutoCareApplication.java      # Application entry point
│       │   │   ├── common/                       # Centralized utilities, DTOs, and error advice
│       │   │   │   ├── dto/                      # ApiResponse, ErrorResponse
│       │   │   │   ├── exception/                # ApiException, GlobalExceptionHandler
│       │   │   │   └── util/                     # AppConstants
│       │   │   ├── config/                       # JpaConfig, WebMvcConfig
│       │   │   ├── health/                       # Health check feature module
│       │   │   │   ├── controller/               # HealthController (GET /api/v1/health)
│       │   │   │   ├── dto/                      # HealthResponse
│       │   │   │   └── service/                  # HealthService
│       │   │   └── security/                     # SecurityFilterChain, CSRF & JSON handlers
│       │   └── resources/
│       │       ├── application.yml               # Externalized configuration
│       │       └── db/migration/
│       │           └── V1__init.sql              # Initial baseline migration
│       └── test/
│           └── java/com/autocare/
│               ├── AutoCareApplicationTests.java # Context startup test
│               ├── health/controller/
│               │   └── HealthControllerTest.java # Public health endpoint test
│               └── security/
│                   └── SecurityConfigTest.java   # Auth, CSRF & 401 JSON tests
└── frontend/                  # React Single-Page Application
    ├── index.html             # HTML entry point
    ├── package.json           # Frontend dependencies and scripts
    ├── vite.config.js         # Vite configuration with /api development proxy
    ├── tailwind.config.js     # Tailwind CSS theme extension
    ├── postcss.config.js      # PostCSS configuration
    └── src/
        ├── main.jsx           # React DOM root entry
        ├── App.jsx            # Application root router and layout
        ├── components/
        │   ├── common/        # ApiStatusBadge component
        │   └── layout/        # Navbar and Footer components
        ├── hooks/             # useHealthCheck hook
        ├── pages/             # LandingPage
        ├── services/          # Axios api client configured with CSRF
        └── styles/            # index.css with Tailwind directives
```

---

## 3. Database Setup (MySQL)

1. Ensure MySQL server is running. (For local XAMPP/MySQL environments, verify the listening port: e.g. `3306` or `3307`).
2. Log in to MySQL as root or an administrative user:
   ```sql
   mysql -u root -p
   ```
3. Create the dedicated development database:
   ```sql
   CREATE DATABASE IF NOT EXISTS autocare_dev CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
   ```
4. Verify configuration:
   - Database name: `autocare_dev`
   - Set environment variables or update `backend/src/main/resources/application.yml` if your credentials differ.

---

## 4. Running the Backend (Spring Boot)

From the project root:

```powershell
cd backend
.\mvnw.cmd spring-boot:run
```

*(On Linux / macOS: `./mvnw spring-boot:run`)*

The backend will start on `http://localhost:8080`.

### Health Check Verification
Open in browser or run via curl/PowerShell:
```bash
curl http://localhost:8080/api/v1/health
```
Response:
```json
{
  "status": "UP",
  "application": "AutoCare"
}
```

Protected endpoints (e.g. `/api/v1/protected`) will reject unauthenticated access with `HTTP 401 Unauthorized` JSON.

---

## 5. Running the Frontend (React + Vite)

From the project root:

```powershell
cd frontend
npm install
npm run dev
```

The React application will launch at:
`http://localhost:5173`

The Vite development server automatically proxies all `/api` requests to `http://localhost:8080`, allowing seamless local communication without wildcard CORS headers.

---

## 6. Running Tests & Production Builds

### Backend Automated Tests
```powershell
cd backend
.\mvnw.cmd test
```

### Backend Production Packaging
```powershell
cd backend
.\mvnw.cmd clean package -DskipTests=false
```

### Frontend Production Build
```powershell
cd frontend
npm run build
```

Production output will be generated inside `frontend/dist/`.
