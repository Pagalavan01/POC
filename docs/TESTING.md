# Testing Documentation — PayTabs Banking POC

## 1. Test Environment

| Item | Environment |
|---|---|
| Backend | Spring Boot |
| Frontend | React + Vite |
| Database | H2 In-Memory |
| Backend test framework | JUnit 5 + MockMvc |
| Frontend checks | Node assertions + Vite build |

---

## 2. Automated Test Execution Summary

| Suite | Command | Result | Duration |
|---|---|---|---|
| Backend JUnit 5 + MockMvc (`mvn test`) | `mvn -f banking-system\backend\pom.xml test -o` | **31 tests run, 0 failures, 0 errors, 0 skipped** (`BUILD SUCCESS`) | `17.989 s` |
| Frontend Utilities (Node ESM assertions) | `node --input-type=module -e "..."` (`currency.js` & `messages.js`) | **16 assertions passed** | `< 1 s` |
| Frontend Production Build (`vite build`) | `npm --prefix banking-system\frontend run build` | **104 modules transformed, built cleanly** | `1.64 s` |

Test classes executed in Maven:
- `com.banking.BankingApplicationTests` (1 test): Context load, seeded users/customers/cards, BCrypt password hashing, SHA-256 PIN hashing, AES-256-GCM card encryption at rest.
- `com.banking.System1GatewayTests` (9 tests): Gateway withdrawal, top-up, unsupported card (`5*`), unknown card (`4*`), incorrect PIN, insufficient balance, negative/zero amount, invalid type, missing fields.
- `com.banking.System2BankingTests` (4 tests): Direct `/process` withdrawal, top-up, declined cases, and 5-thread concurrent withdrawal test verifying pessimistic locking prevents overdraw.
- `com.banking.Phase3SecurityTests` (17 tests): Admin/customer JWT login, invalid credentials (`401`), invalid/expired JWT (`401`), unauthenticated access (`401`), RBAC isolation (`403`), admin transaction listing & pagination, customer balance/history isolation, customer top-up & withdrawal flows, cross-customer card authorization (`403` + `CARD_UNAUTHORIZED`), System 1 card-range checks, and 5-thread concurrent customer withdrawal test.

---

## 3. Scenario Verification Matrix

### Core Banking, Security & Transaction Scenarios

| Test Scenario | Expected Result | Actual Result | Status |
|---|---|---|---|
| Valid withdrawal | Success (`SUCCESS`, balance debited, tx persisted) | `System1GatewayTests.successfulWithdrawalThroughGateway`, `System2BankingTests.processEndpointShouldWithdrawSuccessfully`, `Phase3SecurityTests.customerCanWithdrawSuccessfullyAndAppearsInHistory` returned `200 OK`, `status: "SUCCESS"`, `message: "Withdrawal completed successfully."`, balance updated accurately. | PASS |
| Valid top-up | Success (`SUCCESS`, balance credited, tx persisted) | `System1GatewayTests.successfulTopupThroughGateway`, `System2BankingTests.processEndpointShouldTopupSuccessfully`, `Phase3SecurityTests.customerCanTopUpOwnCardAndInvalidAmountReturnsBadRequest` returned `200 OK`, `status: "SUCCESS"`, `message: "Top-up completed successfully."`, balance updated accurately. | PASS |
| Invalid card (unknown `4*` or malformed) | Declined or Rejected (`400`) | Unknown `4*` card returned `200 OK`, `status: "DECLINED"`, `errorCode: "INVALID_CARD"`, `message: "Invalid card number."`; malformed/empty card returned `400 Bad Request`, `errorCode: "INVALID_CARD_FORMAT"`, `message: "Please enter a valid 16-digit card number."`. | PASS |
| Incorrect PIN | Declined (`DECLINED`, balance unchanged) | `System1GatewayTests.incorrectPinIsDeclinedAndBalanceUnchanged`, `System2BankingTests` & `Phase3SecurityTests` returned `200 OK`, `status: "DECLINED"`, `errorCode: "INCORRECT_PIN"`, `message: "Incorrect card PIN."`; balance unchanged. | PASS |
| Insufficient balance | Declined (`DECLINED`, balance unchanged) | `System1GatewayTests.insufficientBalanceIsDeclinedAndBalanceUnchanged`, `System2BankingTests` & `Phase3SecurityTests` returned `200 OK`, `status: "DECLINED"`, `errorCode: "INSUFFICIENT_BALANCE"`, `message: "Insufficient balance."`; balance unchanged. | PASS |
| Card not starting with 4 | Declined by System 1 (`DECLINED`, masked PAN logged) | `System1GatewayTests.unsupportedCardRangeIsDeclinedAndRecordedWithoutFullCardNumber` & `Phase3SecurityTests.customerPortalCardRangeAndValidationChecksThroughSystem1` returned `200 OK`, `status: "DECLINED"`, `errorCode: "CARD_NOT_SUPPORTED"`, `message: "Unsupported card."`. | PASS |
| Negative / zero amount | Rejected (`400 Bad Request`) | `System1GatewayTests.negativeAndZeroAmountsReturnBadRequest` & `Phase3SecurityTests` returned `400 Bad Request`, `status: "ERROR"`, `errorCode: "INVALID_AMOUNT"`, `message: "Invalid transaction amount."`. | PASS |
| Customer accesses another account / card | Access denied (`403 Forbidden`) | `Phase3SecurityTests.customerCanViewOnlyOwnTransactionHistory` isolated data; `customerWithdrawalSecurityAndIsolationChecks` rejected Alice using Bob's card with `403`, `errorCode: "CARD_UNAUTHORIZED"`, `message: "Card not authorized for this account."`. | PASS |
| Admin views transactions | All transactions visible (masked PANs, pagination) | `Phase3SecurityTests.adminCanAccessAllTransactionsAndCustomerCannotAccessCustomerEndpoints` returned `200 OK` with all transactions, masked card numbers, and working `?page=0&size=1` pagination. | PASS |
| Concurrent withdrawals | No overdraw under parallel load | `System2BankingTests.concurrentWithdrawalsShouldNotOverdrawCard` & `Phase3SecurityTests.concurrentCustomerWithdrawalsCannotOverdrawAccount` (5 threads × ₹200 against ₹500): 2 succeeded, 3 declined, final balance `100.00`. | PASS |

### Authentication, Authorization, Currency & Notification Scenarios

| Test Scenario | Expected Result | Actual Result | Status |
|---|---|---|---|
| Admin & Customer JWT login | `200 OK` with signed JWT & user info | `Phase3SecurityTests.adminLoginSucceedsAndReturnsSignedJwt` & `customerLoginSucceedsAndReturnsSignedJwt` returned valid HS256 JWTs without `passwordHash`. | PASS |
| Invalid credentials on `/auth/login` | `401 Unauthorized` (`INVALID_CREDENTIALS`) | `Phase3SecurityTests.incorrectPasswordAndUnknownUsernameAreRejectedWith401` returned `401`, `errorCode: "INVALID_CREDENTIALS"`, `message: "Invalid username or password."`. | PASS |
| Invalid or expired JWT | `401 Unauthorized` (`SESSION_EXPIRED` / `AUTH_INVALID`) | `Phase3SecurityTests.invalidAndExpiredJwtTokensAreRejectedWith401` returned `401` with `message: "Your session has expired. Please log in again."`. | PASS |
| Customer calls `/admin/*`, `/transaction`, or `/process` | `403 Forbidden` | `Phase3SecurityTests.customerCannotAccessAdminOrInternalTransactionApis` returned `403`. | PASS |
| Admin calls `/customer/balance` or `/customer/withdraw` | `403 Forbidden` | `Phase3SecurityTests` returned `403`. | PASS |
| INR currency formatting (`currency.js`) | Indian numbering with `₹` (`₹1,00,000.00`) | Node ESM assertions verified `formatCurrency(100000) === "₹1,00,000.00"`, `1500 === "₹1,500.00"`, `0 === "₹0.00"`. | PASS |
| Customer & global message mapping (`messages.js`) | Standardized messages for success, decline, 401, 403, network, timeout, 503 | Node ESM assertions verified `TOPUP_SUCCESS`, `WITHDRAW_SUCCESS`, `REQUEST_TIMEOUT`, `NETWORK_ERROR`, `SERVER_UNAVAILABLE`, `SESSION_EXPIRED`, `CARD_UNAUTHORIZED` (with and without `errorCode`), `INSUFFICIENT_BALANCE`, `INCORRECT_PIN`, `UNSUPPORTED_CARD`, and `formatAdminReason`. | PASS |
| USD / `$` removal check | Zero `USD`, `dollar`, or `en-US` in `backend/src/main` & `frontend/src` | PowerShell `Select-String` across source files confirmed zero remaining USD labels or `$` currency formatting. | PASS |
| Interactive browser UI flows (forms, modals, live network) | Inline validation, confirmation modal, duplicate-submit guard | Verified by Vite production build (`104` modules); live browser E2E automation was not executed in this run. | NOT RUN (Manual / E2E) |
