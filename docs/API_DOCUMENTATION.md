# API Documentation — PayTabs Banking POC

Base URL: `http://localhost:8080`

All JSON error and transaction responses follow the unified `BankingResponse` structure where applicable:

```json
{
  "status": "SUCCESS | DECLINED | ERROR",
  "errorCode": "OPTIONAL_MACHINE_READABLE_CODE",
  "message": "Human-readable message",
  "transactionId": 1,
  "amount": 500.00,
  "balance": 2000.00
}
```

Fields that are `null` are omitted (`@JsonInclude(JsonInclude.Include.NON_NULL)`).

---

## 1. Authentication

### `POST /auth/login`

- **Purpose**: Authenticates a user (Customer or Super Admin) and returns a signed HS256 Bearer JWT.
- **Authentication**: Public (no token required).
- **Headers**: `Content-Type: application/json`

**Request Body:**

```json
{
  "username": "alice",
  "password": "password123"
}
```

**Success Response (`200 OK`):**

```json
{
  "token": "eyJhbGciOiJIUzI1NiJ9...",
  "tokenType": "Bearer",
  "user": {
    "id": 2,
    "username": "alice",
    "role": "CUSTOMER"
  }
}
```

**Error Responses:**
- `400 Bad Request` — Missing username or password:
  ```json
  {
    "status": "ERROR",
    "errorCode": "GATEWAY_VALIDATION_FAILED",
    "message": "Username and password are required."
  }
  ```
- `401 Unauthorized` — Invalid credentials:
  ```json
  {
    "status": "ERROR",
    "errorCode": "INVALID_CREDENTIALS",
    "message": "Invalid username or password."
  }
  ```

---

## 2. Customer Portal Endpoints (`ROLE_CUSTOMER`)

All `/customer/*` endpoints require `Authorization: Bearer <jwt_token>` for a user with role `CUSTOMER`. Customer identity is always derived from the JWT principal.

### `GET /customer/balance`

- **Purpose**: Retrieves the authenticated customer's primary card balance (in INR) and masked card number.
- **Headers**: `Authorization: Bearer <token>`

**Success Response (`200 OK`):**

```json
{
  "balance": 1500.00,
  "cardNumber": "**** **** **** 1234"
}
```

**Error Responses:**
- `401 Unauthorized` (`SESSION_EXPIRED`, `AUTH_INVALID`, or `AUTH_REQUIRED`)
- `403 Forbidden` (`ACCESS_DENIED`) if called by an `ADMIN`
- `404 Not Found` (`RESOURCE_NOT_FOUND`) if customer profile or card is missing

---

### `GET /customer/transactions`

- **Purpose**: Retrieves the authenticated customer's transaction history, ordered newest first.
- **Headers**: `Authorization: Bearer <token>`

**Success Response (`200 OK`):**

```json
[
  {
    "id": 2,
    "maskedCardNumber": "**** **** **** 1234",
    "type": "WITHDRAW",
    "amount": 250.00,
    "status": "SUCCESS",
    "reason": "Withdrawal completed successfully.",
    "timestamp": "2026-12-01T16:40:12.123456"
  },
  {
    "id": 1,
    "maskedCardNumber": "**** **** **** 1234",
    "type": "TOPUP",
    "amount": 500.00,
    "status": "SUCCESS",
    "reason": "Top-up completed successfully.",
    "timestamp": "2026-12-01T16:38:05.123456"
  }
]
```

**Error Responses:** `401 Unauthorized`, `403 Forbidden`, `404 Not Found`.

---

### `POST /customer/topup`

- **Purpose**: Tops up the authenticated customer's card through System 1 (card format and `'4'` range check) and System 2 (row-locked `BigDecimal` credit).
- **PIN Requirement**: **Not required.** Authenticated customer top-ups do not require a PIN in the request body; System 2 (`BankingService.processAuthenticatedTopUp`) skips PIN verification for this flow.
- **Headers**: `Authorization: Bearer <token>`, `Content-Type: application/json`

**Request Body:**

```json
{
  "cardNumber": "4111111111111234",
  "amount": 500.00
}
```

**Success Response (`200 OK`):**

```json
{
  "status": "SUCCESS",
  "message": "Top-up completed successfully.",
  "transactionId": 1,
  "amount": 500.00,
  "balance": 2000.00
}
```

**Declined Response (`200 OK`, unsupported card not starting with `4`):**

```json
{
  "status": "DECLINED",
  "errorCode": "CARD_NOT_SUPPORTED",
  "message": "Unsupported card."
}
```

**Error Responses:**
- `400 Bad Request` — Invalid card format (`INVALID_CARD_FORMAT`) or non-positive amount (`INVALID_AMOUNT`)
- `401 Unauthorized` — Missing, invalid, or expired JWT
- `403 Forbidden` — Card belongs to another customer (`CARD_UNAUTHORIZED`: `"Card not authorized for this account."`) or caller is not `CUSTOMER` (`ACCESS_DENIED`)
- `404 Not Found` — Unknown card starting with `4` (`INVALID_CARD`: `"Invalid card number."`)

---

### `POST /customer/withdraw`

- **Purpose**: Withdraws funds from the authenticated customer's card through System 1 (card format and `'4'` range check) and System 2 (PIN verification, balance check, and row-locked debit).
- **PIN Requirement**: **Required.** A valid 4-digit `pin` must be provided and verified against the stored SHA-256 PIN hash in System 2.
- **Headers**: `Authorization: Bearer <token>`, `Content-Type: application/json`

**Request Body:**

```json
{
  "cardNumber": "4111111111111234",
  "amount": 250.00,
  "pin": "1234"
}
```

**Success Response (`200 OK`):**

```json
{
  "status": "SUCCESS",
  "message": "Withdrawal completed successfully.",
  "transactionId": 2,
  "amount": 250.00,
  "balance": 1250.00
}
```

**Declined Responses (`200 OK`):**
- Incorrect PIN: `errorCode: "INCORRECT_PIN"`, `message: "Incorrect card PIN."`
- Insufficient balance: `errorCode: "INSUFFICIENT_BALANCE"`, `message: "Insufficient balance."`
- Unsupported card (not starting with `4`): `errorCode: "CARD_NOT_SUPPORTED"`, `message: "Unsupported card."`
- Unknown card starting with `4`: `errorCode: "INVALID_CARD"`, `message: "Invalid card number."`

**Error Responses:**
- `400 Bad Request` (`INVALID_CARD_FORMAT`, `INVALID_AMOUNT`, `GATEWAY_VALIDATION_FAILED`)
- `401 Unauthorized`
- `403 Forbidden` (`CARD_UNAUTHORIZED` if card belongs to another customer; `ACCESS_DENIED` if non-`CUSTOMER`)

---

## 3. Super Admin & Internal System Endpoints (`ROLE_ADMIN`)

All `/admin/*`, `/transaction`, and `/process` endpoints require `Authorization: Bearer <jwt_token>` for a user with role `ADMIN`.

> [!NOTE]
> `/transaction` (System 1) and `/process` (System 2) are **internal system endpoints** restricted to `ADMIN`/trusted gateway callers. Customers must never call these endpoints directly; all customer-facing operations must go through `/customer/topup` and `/customer/withdraw` in the Customer Portal.

### `GET /admin/transactions`

- **Purpose**: Retrieves all system transactions ordered newest first. Supports optional pagination.
- **Headers**: `Authorization: Bearer <token>`
- **Query Parameters** *(optional)*:
  - `page` (integer, `>= 0`, default `0` when `size` is provided)
  - `size` (integer, `1`–`100`, default `20` when `page` is provided)

**Success Response (`200 OK` without pagination params):**
Returns an array of `TransactionRecordResponse` objects (same schema as `GET /customer/transactions`).

**Success Response (`200 OK` with `?page=0&size=10`):**
Returns a Spring Data `Page<TransactionRecordResponse>` object (`content`, `totalElements`, `totalPages`, `number`, `size`, etc.).

**Error Responses:**
- `400 Bad Request` — Invalid `page` or `size` parameters (`GATEWAY_VALIDATION_FAILED`)
- `401 Unauthorized`
- `403 Forbidden` (`ACCESS_DENIED`) if called by a `CUSTOMER`

---

### `POST /transaction` (System 1 — Transaction Gateway, Internal)

- **Purpose**: Internal gateway endpoint validating fields and card range (`4*`) before delegating to System 2.
- **PIN Requirement**: **Required** (`pin` is validated by `BankingService.validateBasicFields` for both `"withdraw"` and `"topup"` on this internal endpoint; customer portal top-ups use `/customer/topup` which skips PIN verification).
- **Headers**: `Authorization: Bearer <token>`, `Content-Type: application/json`

**Request Body:**

```json
{
  "cardNumber": "4111111111111234",
  "pin": "1234",
  "amount": 500.00,
  "type": "withdraw"
}
```

(`type` accepts `"withdraw"` or `"topup"`, case-insensitive.)

**Responses:**
- `200 OK`: `BankingResponse` with `status: "SUCCESS"` or `status: "DECLINED"` (`CARD_NOT_SUPPORTED`, `INVALID_CARD`, `INCORRECT_PIN`, `INSUFFICIENT_BALANCE`). Unknown `4*` cards are recorded as `DECLINED` (`INVALID_CARD`).
- `400 Bad Request`: `BankingResponse` with `status: "ERROR"` (`INVALID_CARD_FORMAT`, `INVALID_AMOUNT`, `GATEWAY_VALIDATION_FAILED`).
- `401 Unauthorized` / `403 Forbidden`.

---

### `POST /process` (System 2 — Banking Core, Internal)

- **Purpose**: Internal core banking endpoint that locks the card row, verifies the SHA-256 PIN hash, updates balance, and persists the transaction record.
- **PIN Requirement**: **Required** when invoking `POST /process` directly (for both `"withdraw"` and `"topup"`). By contrast, authenticated customer top-ups routed from `/customer/topup` invoke `BankingService.processAuthenticatedTopUp`, which skips PIN verification.
- **Headers**: `Authorization: Bearer <token>`, `Content-Type: application/json`

**Request Body:**

```json
{
  "cardNumber": "4111111111111234",
  "pin": "1234",
  "amount": 250.00,
  "type": "withdraw"
}
```

**Responses:**
- `200 OK`: `BankingResponse` with `status: "SUCCESS"` or `status: "DECLINED"` (`INVALID_CARD`, `INCORRECT_PIN`, `INSUFFICIENT_BALANCE`). Unknown `4*` cards are recorded as `DECLINED` (`INVALID_CARD`).
- `400 Bad Request`: `BankingResponse` with `status: "ERROR"`.
- `401 Unauthorized` / `403 Forbidden`.

---

## 4. Standardized Error Codes Reference

| `errorCode` | HTTP Status | Backend / Admin Message | Customer Portal Message |
|---|---|---|---|
| `INVALID_CARD_FORMAT` | `400` | `Please enter a valid 16-digit card number.` | `Please enter a valid 16-digit card number.` |
| `INVALID_CARD` | `200` (`DECLINED` on `/customer/withdraw`, `/transaction`, `/process`) / `404` (on `/customer/topup`) | `Invalid card number.` | `We couldn't validate this card. Please check your card details.` |
| `CARD_NOT_SUPPORTED` | `200` (`DECLINED`) | `Unsupported card.` | `This card is not supported. Please use a supported card.` |
| `CARD_UNAUTHORIZED` | `403` | `Card not authorized for this account.` | `The entered card is not authorized for this account. Please verify your card details and try again.` |
| `INCORRECT_PIN` | `200` (`DECLINED`) | `Incorrect card PIN.` | `Incorrect card PIN. Please try again.` |
| `INSUFFICIENT_BALANCE` | `200` (`DECLINED`) | `Insufficient balance.` | `Insufficient balance. Please enter a lower amount.` |
| `INVALID_AMOUNT` | `400` | `Invalid transaction amount.` | `Please enter a valid amount.` |
| `GATEWAY_VALIDATION_FAILED` | `400` | `Transaction gateway validation failed.` | `Your transaction could not be processed. Please try again later.` |
| `BANKING_PROCESSING_FAILURE` | `503` | `Banking system processing failure.` | `Banking services are temporarily unavailable. Please try again later.` |
| `INTERNAL_ERROR` | `500` | `Internal processing error.` | `Your transaction could not be processed. Please try again later.` |
| `SESSION_EXPIRED` / `AUTH_INVALID` / `AUTH_REQUIRED` | `401` | `Your session has expired. Please log in again.` | `Your session has expired. Please log in again.` |
| `INVALID_CREDENTIALS` | `401` | `Invalid username or password.` | `Invalid username or password. Please try again.` |
| `ACCESS_DENIED` | `403` | `Access denied: insufficient permissions.` | `You do not have permission to perform this action.` |
