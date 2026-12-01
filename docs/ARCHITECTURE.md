# Architecture — PayTabs Banking POC

## 1. High-Level Overview

The PayTabs Banking POC is a full-stack banking application composed of a **Spring Boot 3 (Java 21)** backend and a **React 18 (Vite)** frontend. It implements a two-tier transaction processing architecture (**System 1: Transaction Gateway** and **System 2: Banking Core**) protected by stateless JWT authentication and role-based access control (RBAC).

```text
+-----------------------+        HTTPS/HTTP (JSON + JWT)        +-----------------------------------+
|  React Frontend       | ------------------------------------> |  Spring Security Filter Chain     |
|  (Vite, port 5173)    |                                       |  (JwtAuthenticationFilter)        |
+-----------------------+                                       +-----------------------------------+
                                                                                  |
          +-----------------------------------------------------------------------+
          |
          v
+-----------------------------------+       +-----------------------------------+
|  Customer Portal API (/customer/*)|       |  Super Admin API (/admin/*)       |
|  Role: CUSTOMER                   |       |  Role: ADMIN                      |
|  CustomerController/Service       |       |  AdminController                  |
+-----------------------------------+       +-----------------------------------+
          |                                                   |
          | Ownership check                                   | Read-only audit queries
          v                                                   v
+-----------------------------------+               +-------------------+
|  System 1: Transaction Gateway    |               |  TransactionRepo  |
|  TransactionService (/transaction)|               +-------------------+
|  - Validates card format (16-dig) |
|  - Enforces card range ('4'...)   |
+-----------------------------------+
          |
          v
+-----------------------------------+
|  System 2: Banking Core           |
|  BankingService (/process)        |
|  - Pessimistic row lock (Card)    |
|  - Constant-time SHA-256 PIN check|
|  - BigDecimal balance math (INR)  |
|  - Persists SUCCESS/DECLINED tx   |
+-----------------------------------+
          |
          v
+-----------------------------------+
|  H2 In-Memory Database (JPA)      |
|  Tables: users, customers,        |
|          cards, transactions      |
+-----------------------------------+
```

### Transaction Flow

1. Customer submits a transaction (Top-Up or Withdrawal) from the React portal.
2. Customer API (`/customer/topup` or `/customer/withdraw`) validates the authenticated user's identity from the JWT and verifies card ownership.
3. System 1 (`TransactionService`) validates the 16-digit card format and supported card range (cards must start with `4`).
4. System 2 (`BankingService`) acquires a pessimistic write lock on the card row, verifies the PIN where required (required for withdrawals; skipped for authenticated customer top-ups), checks the balance, and processes the transaction.
5. The transaction result (`SUCCESS` or `DECLINED` with a standardized reason) is persisted to the `transactions` table.
6. The response is returned to the customer and rendered with INR (`₹`) formatting and standardized notifications.

---

## 2. Backend Module Structure

Located under `banking-system/backend/src/main/java/com/banking/`:

- **`system1/` (Transaction Gateway)**
  - `TransactionController`: Exposes `POST /transaction` (`ROLE_ADMIN`).
  - `TransactionService`: Validates 16-digit card format, positive amounts, and card-range routing (only cards starting with `4` are supported; others are declined as `CARD_NOT_SUPPORTED` and recorded via `BankingService.recordDeclinedAttempt`).
- **`system2/` (Banking Core)**
  - `BankingController`: Exposes `POST /process` (`ROLE_ADMIN`).
  - `BankingService`: Performs pessimistic write locking (`findByCardNumberForUpdate`), SHA-256 PIN verification (`PinHashService`), `BigDecimal` balance updates (`HALF_UP`, scale 2), and persists both `SUCCESS` and `DECLINED` `Transaction` audit records.
  - `PinHashService`: Hashes and verifies 4-digit PINs using SHA-256 with constant-time comparison (`MessageDigest.isEqual`).
- **`customer/` (Customer Self-Service)**
  - `CustomerController` & `CustomerService`: Exposes `/customer/balance`, `/customer/transactions`, `/customer/topup`, and `/customer/withdraw` (`ROLE_CUSTOMER`). Derives customer identity strictly from the JWT `Authentication` principal, verifies card ownership (`assertCardNotOwnedByAnotherCustomer`), and routes transactions through System 1 to System 2.
- **`admin/` (Super Admin Operations)**
  - `AdminController`: Exposes `GET /admin/transactions` (`ROLE_ADMIN`) with optional pagination (`page`, `size`).
- **`security/`**
  - `SecurityConfig`: Stateless session policy, CORS (`http://localhost:5173`, `http://127.0.0.1:5173`), route-level authorization (`/auth/login` and `/h2-console/**` public; `/customer/**` for `CUSTOMER`; `/admin/**`, `/transaction`, `/process` for `ADMIN`).
  - `JwtAuthenticationFilter` & `JwtService`: Validates HS256 JWTs and returns `401` JSON payloads with `errorCode` on missing, invalid, or expired tokens.
  - `AuthController` & `AuthService`: Authenticates users against BCrypt password hashes and issues JWTs.
  - `CardEncryptionService` & `CardNumberEncryptor`: JPA `AttributeConverter` encrypting card numbers at rest with AES-256-GCM (random IV per encryption) while storing a deterministic SHA-256 lookup hash (`card_number_hash`).
- **`exception/`**
  - `BankingErrorCodes`: Centralized error codes and standardized backend/admin messages.
  - `GlobalExceptionHandler`: `@RestControllerAdvice` mapping validation, auth, authorization, database, and unexpected errors to sanitized `BankingResponse` JSON without exposing stack traces or internal details.
- **`model/` & `repository/`**
  - `User`, `Customer`, `Card`, `Transaction` entities and Spring Data JPA repositories.
- **`config/`**
  - `DataInitializer`: Seeds `admin`, `alice`, and `bob` accounts on startup when the database is empty.

---

## 3. Frontend Module Structure

Located under `banking-system/frontend/src/`:

- **`utils/currency.js`**: Centralized INR currency formatter (`Intl.NumberFormat('en-IN', { style: 'currency', currency: 'INR', minimumFractionDigits: 2, maximumFractionDigits: 2 })`, e.g., `₹1,00,000.00`).
- **`utils/messages.js`**: Centralized customer, global, and Super Admin message definitions, `mapApiErrorToMessage`, `mapTransactionDeclineToMessage`, and `formatAdminReason`.
- **`services/api.js`**: Axios client (`baseURL: http://localhost:8080`, `timeout: 15000` ms) with JWT request interceptor and `401` session-expiration / error-normalization response interceptor.
- **`context/AuthContext.jsx`**: Manages `sessionStorage` JWT/user state and listens for `banking:auth-expired` events.
- **`pages/`**:
  - `LoginPage.jsx`: Authentication form with inline validation and duplicate-submission guard.
  - `CustomerDashboard.jsx`: Balance overview, Top-Up form, Withdrawal form (with confirmation modal and immediate PIN clearing), inline validation, standardized banners, and transaction history.
  - `AdminDashboard.jsx`: Transaction statistics (counts and INR totals), search/status/type/date filters, pagination, and normalized decline reasons.
- **`components/` & `layouts/`**: `ProtectedRoute.jsx`, `ConfirmModal.jsx`, `StatusBadge.jsx`, `CustomerLayout.jsx`, `AdminLayout.jsx`.

---

## 4. Security & Data Protection Design

1. **Passwords**: Hashed with BCrypt (`BCryptPasswordEncoder`).
2. **Card PINs**: Hashed with SHA-256 (`PinHashService`) and verified in constant time (`MessageDigest.isEqual`); cleared from React state immediately on withdrawal submission. While constant-time comparison mitigates timing side-channel attacks, plain SHA-256 is a POC simplification and is not ideal for storing a 4-digit PIN in production because the 10,000-combination PIN space is very small (a salted, memory-hard or slow KDF such as Argon2 or BCrypt should be used in production).
3. **Card Numbers & Key Management**:
   - Card numbers are encrypted at rest in H2 using AES-256-GCM (`CardEncryptionService` / `CardNumberEncryptor`) with a fresh random 12-byte IV per encryption (`Base64(IV || ciphertext + 128-bit GCM tag)`), and masked (`**** **** **** 1234`) in all API responses and transaction records.
   - A deterministic SHA-256 hex digest (`card_number_hash`) is stored alongside the encrypted column to support indexed database lookups without exposing plaintext card numbers.
   - **AES Key Management**: `CardEncryptionService` reads a Base64-encoded 256-bit (32-byte) key from the `banking.security.card-encryption-key` configuration property. When no external key is configured, it generates an ephemeral 256-bit AES key (`EPHEMERAL_JVM_KEY`) once per JVM startup via `KeyGenerator.getInstance("AES")` and `SecureRandom` so no secret is hardcoded in source control while keeping shared in-memory H2 contexts consistent for the JVM lifetime.
4. **Concurrency Control**: `CardRepository.findByCardNumberForUpdate` uses `LockModeType.PESSIMISTIC_WRITE` so concurrent withdrawals cannot overdraw a card.
5. **JWT Signing**: Uses `JWT_SECRET` environment variable when provided, or generates an ephemeral HS256 key per JVM in development so no secret is hardcoded in source control.
