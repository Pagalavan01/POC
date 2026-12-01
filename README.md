# PayTabs Banking POC

A full-stack simplified banking proof-of-concept featuring a **Customer Self-Service Portal** and a **Super Admin Operations Dashboard**, built with **Spring Boot 3 (Java 21)** and **React 18 (Vite)**.

---

## Documentation

- [Architecture Guide](docs/ARCHITECTURE.md) — System 1 & System 2 design, security controls, and module structure.
- [API Documentation](docs/API_DOCUMENTATION.md) — Complete REST endpoint reference, request/response examples, and error codes.
- [Testing Documentation](docs/TESTING.md) — Automated test suite results and scenario verification matrix.

---

## Project Overview & Objectives

- Demonstrate a clean separation between a **Transaction Gateway (System 1)** for card format/range routing and a **Banking Core (System 2)** for PIN authentication, row-locked balance updates, and transaction auditing.
- Provide role-isolated portals for **Customers** (balance, INR top-up, PIN-verified INR withdrawal, transaction history) and **Super Admins** (system-wide transaction monitoring, filtering, pagination, and decline reason auditing).
- Display all monetary amounts in **Indian Rupees (`₹` / INR)** with Indian number formatting (e.g., `₹1,00,000.00`) and standardized, user-safe banking notifications.

---

## Technology Stack

- **Backend**: Java 21, Spring Boot 3.3.5, Spring Web, Spring Data JPA, Spring Security, JJWT 0.12.6, H2 In-Memory Database
- **Frontend**: React 18.3.1, Vite 6.0.5, React Router 6, Axios 1.7.9
- **Testing**: JUnit 5, Spring Boot Test (`MockMvc`), Spring Security Test

---

## Prerequisites

- **Java JDK 21**
- **Apache Maven 3.9+**
- **Node.js 18+** and **npm**

---

## Setup & Execution

### 1. Backend Setup (Spring Boot)

From the repository root (`POC/`):

```powershell
# Optional (recommended outside local dev): set a 32+ byte JWT signing secret
$env:JWT_SECRET = "your-development-secret-key-at-least-32-chars"

# Run the backend server on http://localhost:8080
mvn -f banking-system\backend\pom.xml spring-boot:run
```

> If `JWT_SECRET` is not set, `JwtService` generates an ephemeral HS256 key per JVM startup so no secret is hardcoded in source control.

### 2. Frontend Setup (React + Vite)

In a separate terminal from `POC/`:

```powershell
# Install dependencies (first time only)
npm --prefix banking-system\frontend install

# Start the development server on http://localhost:5173
npm --prefix banking-system\frontend run dev
```

Open **http://localhost:5173** in your browser.

---

## Database Configuration

The backend uses an in-memory **H2** database configured in `banking-system/backend/src/main/resources/application.properties`:

- **JDBC URL**: `jdbc:h2:mem:bankingdb;DB_CLOSE_DELAY=-1;DB_CLOSE_ON_EXIT=FALSE`
- **Username**: `sa` (empty password)
- **H2 Web Console**: `http://localhost:8080/h2-console`

Sample users, customers, and cards are automatically seeded on startup by `DataInitializer.java` when the `users` table is empty.

---

## Authentication & Authorization

- **Stateless JWT**: `POST /auth/login` validates BCrypt password hashes and returns a signed Bearer JWT (`1` hour default expiration via `jwt.expiration-ms`).
- **Role-Based Access Control**:
  - `ROLE_CUSTOMER`: `/customer/balance`, `/customer/transactions`, `/customer/topup`, `/customer/withdraw` (always scoped to the authenticated JWT user; cross-customer card usage returns `403` `CARD_UNAUTHORIZED`).
  - `ROLE_ADMIN`: `/admin/transactions`, `/transaction` (System 1), `/process` (System 2).
- **Card & PIN Security**:
  - Card numbers are encrypted at rest with AES-256-GCM (`CardNumberEncryptor`) and masked (`**** **** **** 1234`) in all responses and logs.
  - Card PINs are stored as SHA-256 hashes and verified in constant time.
  - Only cards starting with `4` (16 digits) are supported by System 1.

---

## Sample Credentials (Development Only)

| Role | Username | Password | Card Number | Card PIN | Initial Balance |
|---|---|---|---|---|---|
| Super Admin (`ADMIN`) | `admin` | `admin123` | — | — | — |
| Customer 1 (`CUSTOMER`) | `alice` | `password123` | `4111111111111234` | `1234` | `₹1,500.00` |
| Customer 2 (`CUSTOMER`) | `bob` | `password123` | `4111111111115678` | `9876` | `₹500.00` |

---

## Running Tests

```powershell
# Backend test suite (31 JUnit + MockMvc tests)
mvn -f banking-system\backend\pom.xml test

# Frontend production build check
npm --prefix banking-system\frontend run build
```

See [docs/TESTING.md](docs/TESTING.md) for detailed test results.
