package com.banking;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.banking.customer.dto.TopUpRequest;
import com.banking.customer.dto.WithdrawRequest;
import com.banking.customer.service.CustomerService;
import com.banking.exception.BankingErrorCodes;
import com.banking.model.Card;
import com.banking.model.Transaction;
import com.banking.model.Transaction.TransactionStatus;
import com.banking.model.Transaction.TransactionType;
import com.banking.model.User;
import com.banking.repository.CardRepository;
import com.banking.repository.TransactionRepository;
import com.banking.repository.UserRepository;
import com.banking.security.JwtService;
import com.banking.security.dto.LoginRequest;
import com.banking.system1.dto.TransactionRequest;
import com.banking.system2.dto.BankingRequest;
import com.banking.system2.dto.BankingResponse;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.jsonwebtoken.Claims;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@SpringBootTest
@AutoConfigureMockMvc
class Phase3SecurityTests {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private CardRepository cardRepository;

    @Autowired
    private TransactionRepository transactionRepository;

    @Autowired
    private JwtService jwtService;

    @Autowired
    private BCryptPasswordEncoder passwordEncoder;

    @Autowired
    private CustomerService customerService;

    @BeforeEach
    @AfterEach
    void resetTestState() {
        transactionRepository.deleteAll();

        Card aliceCard = cardRepository.findByCardNumber("4111111111111234").orElseThrow();
        aliceCard.setBalance(new BigDecimal("1500.00"));
        cardRepository.save(aliceCard);

        Card bobCard = cardRepository.findByCardNumber("4111111111115678").orElseThrow();
        bobCard.setBalance(new BigDecimal("500.00"));
        cardRepository.save(bobCard);
    }

    // --- Authentication & JWT tests ---

    @Test
    void adminLoginSucceedsAndReturnsSignedJwt() throws Exception {
        MvcResult result = mockMvc.perform(post("/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new LoginRequest("admin", "admin123"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").isNotEmpty())
                .andExpect(jsonPath("$.tokenType").value("Bearer"))
                .andExpect(jsonPath("$.user.username").value("admin"))
                .andExpect(jsonPath("$.user.role").value("ADMIN"))
                .andExpect(jsonPath("$.user.passwordHash").doesNotExist())
                .andReturn();

        JsonNode json = objectMapper.readTree(result.getResponse().getContentAsString());
        Claims claims = jwtService.parseAndValidate(json.get("token").asText());
        assertThat(jwtService.extractUsername(claims)).isEqualTo("admin");
        assertThat(jwtService.extractRole(claims)).isEqualTo("ADMIN");
        assertThat(jwtService.extractUserId(claims)).isNotNull();
    }

    @Test
    void customerLoginSucceedsAndReturnsSignedJwt() throws Exception {
        MvcResult result = mockMvc.perform(post("/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new LoginRequest("alice", "password123"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").isNotEmpty())
                .andExpect(jsonPath("$.tokenType").value("Bearer"))
                .andExpect(jsonPath("$.user.username").value("alice"))
                .andExpect(jsonPath("$.user.role").value("CUSTOMER"))
                .andExpect(jsonPath("$.user.passwordHash").doesNotExist())
                .andReturn();

        JsonNode json = objectMapper.readTree(result.getResponse().getContentAsString());
        Claims claims = jwtService.parseAndValidate(json.get("token").asText());
        assertThat(jwtService.extractUsername(claims)).isEqualTo("alice");
        assertThat(jwtService.extractRole(claims)).isEqualTo("CUSTOMER");
    }

    @Test
    void incorrectPasswordAndUnknownUsernameAreRejectedWith401() throws Exception {
        mockMvc.perform(post("/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new LoginRequest("alice", "wrongpass"))))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value("ERROR"))
                .andExpect(jsonPath("$.errorCode").value(BankingErrorCodes.INVALID_CREDENTIALS))
                .andExpect(jsonPath("$.message").value(BankingErrorCodes.MSG_INVALID_CREDENTIALS));

        mockMvc.perform(post("/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new LoginRequest("unknownuser", "password123"))))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value("ERROR"))
                .andExpect(jsonPath("$.errorCode").value(BankingErrorCodes.INVALID_CREDENTIALS))
                .andExpect(jsonPath("$.message").value(BankingErrorCodes.MSG_INVALID_CREDENTIALS));
    }

    @Test
    void invalidAndExpiredJwtTokensAreRejectedWith401() throws Exception {
        mockMvc.perform(get("/customer/balance")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer invalid.jwt.token"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value("ERROR"))
                .andExpect(jsonPath("$.errorCode").value(BankingErrorCodes.AUTH_INVALID))
                .andExpect(jsonPath("$.message").value(BankingErrorCodes.MSG_SESSION_EXPIRED));

        User alice = userRepository.findByUsername("alice").orElseThrow();
        String expiredToken = jwtService.generateToken(alice, -5000L);

        mockMvc.perform(get("/customer/balance")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + expiredToken))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value("ERROR"))
                .andExpect(jsonPath("$.errorCode").value(BankingErrorCodes.SESSION_EXPIRED))
                .andExpect(jsonPath("$.message").value(BankingErrorCodes.MSG_SESSION_EXPIRED));
    }

    // --- Role-Based Authorization tests ---

    @Test
    void unauthenticatedUsersCannotAccessProtectedApis() throws Exception {
        mockMvc.perform(get("/customer/balance")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/customer/transactions")).andExpect(status().isUnauthorized());
        mockMvc.perform(post("/customer/topup")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"amount\":100}"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/admin/transactions")).andExpect(status().isUnauthorized());
        mockMvc.perform(post("/transaction")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(post("/process")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void customerCannotAccessAdminOrInternalTransactionApis() throws Exception {
        String aliceToken = loginAndGetToken("alice", "password123");

        mockMvc.perform(get("/admin/transactions")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + aliceToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value("ERROR"));

        // Customers cannot bypass /customer/topup by calling /transaction or /process directly
        BankingRequest directRequest = new BankingRequest("4111111111111234", "1234", new BigDecimal("100"), "withdraw");
        mockMvc.perform(post("/process")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + aliceToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(directRequest)))
                .andExpect(status().isForbidden());

        TransactionRequest gatewayRequest = new TransactionRequest("4111111111111234", "1234", new BigDecimal("100"), "withdraw");
        mockMvc.perform(post("/transaction")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + aliceToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(gatewayRequest)))
                .andExpect(status().isForbidden());
    }

    @Test
    void adminCanAccessAllTransactionsAndCustomerCannotAccessCustomerEndpoints() throws Exception {
        Card aliceCard = cardRepository.findByCardNumber("4111111111111234").orElseThrow();
        Card bobCard = cardRepository.findByCardNumber("4111111111115678").orElseThrow();
        transactionRepository.save(new Transaction(
                aliceCard, TransactionType.TOPUP, new BigDecimal("100.00"), TransactionStatus.SUCCESS, "Top-up successful"));
        transactionRepository.save(new Transaction(
                bobCard, TransactionType.WITHDRAW, new BigDecimal("50.00"), TransactionStatus.SUCCESS, "Withdrawal successful"));

        String adminToken = loginAndGetToken("admin", "admin123");

        mockMvc.perform(get("/admin/transactions")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].maskedCardNumber").isNotEmpty())
                .andExpect(content().string(not(containsString("4111111111111234"))))
                .andExpect(content().string(not(containsString("4111111111115678"))));

        // Optional pagination check
        mockMvc.perform(get("/admin/transactions?page=0&size=1")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.totalElements").value(2));

        // Admin role cannot access CUSTOMER-only endpoints
        mockMvc.perform(get("/customer/balance")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isForbidden());
    }

    // --- Customer Self-Service API tests ---

    @Test
    void customerCanViewOwnBalanceAndCannotSeeAnotherCustomersData() throws Exception {
        String aliceToken = loginAndGetToken("alice", "password123");
        String bobToken = loginAndGetToken("bob", "password123");

        // Even if query params attempt to target another customer/card, backend ignores them and uses JWT
        mockMvc.perform(get("/customer/balance?customerId=2&cardNumber=4111111111115678")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + aliceToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.balance").value(1500.00))
                .andExpect(jsonPath("$.cardNumber").value("**** **** **** 1234"));

        mockMvc.perform(get("/customer/balance")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + bobToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.balance").value(500.00))
                .andExpect(jsonPath("$.cardNumber").value("**** **** **** 5678"));
    }

    @Test
    void customerCanViewOnlyOwnTransactionHistory() throws Exception {
        Card aliceCard = cardRepository.findByCardNumber("4111111111111234").orElseThrow();
        Card bobCard = cardRepository.findByCardNumber("4111111111115678").orElseThrow();

        transactionRepository.save(new Transaction(
                aliceCard, TransactionType.TOPUP, new BigDecimal("200.00"), TransactionStatus.SUCCESS, "Alice top-up"));
        transactionRepository.save(new Transaction(
                bobCard, TransactionType.WITHDRAW, new BigDecimal("75.00"), TransactionStatus.SUCCESS, "Bob withdrawal"));

        String aliceToken = loginAndGetToken("alice", "password123");

        mockMvc.perform(get("/customer/transactions")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + aliceToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].reason").value("Alice top-up"))
                .andExpect(jsonPath("$[0].maskedCardNumber").value("**** **** **** 1234"))
                .andExpect(jsonPath("$[0].timestamp").isNotEmpty())
                .andExpect(content().string(not(containsString("Bob withdrawal"))))
                .andExpect(content().string(not(containsString("4111111111111234"))));
    }

    @Test
    void customerCanTopUpOwnCardAndInvalidAmountReturnsBadRequest() throws Exception {
        String aliceToken = loginAndGetToken("alice", "password123");

        mockMvc.perform(post("/customer/topup")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + aliceToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new TopUpRequest("4111111111111234", new BigDecimal("500")))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("SUCCESS"))
                .andExpect(jsonPath("$.message").value(BankingErrorCodes.MSG_TOPUP_SUCCESS))
                .andExpect(jsonPath("$.amount").value(500.00))
                .andExpect(jsonPath("$.balance").value(2000.00));

        Card aliceCard = cardRepository.findByCardNumber("4111111111111234").orElseThrow();
        assertThat(aliceCard.getBalance()).isEqualByComparingTo("2000.00");

        Card bobCard = cardRepository.findByCardNumber("4111111111115678").orElseThrow();
        assertThat(bobCard.getBalance()).isEqualByComparingTo("500.00");

        // Invalid top-up amount
        mockMvc.perform(post("/customer/topup")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + aliceToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new TopUpRequest("4111111111111234", new BigDecimal("-25")))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value("ERROR"))
                .andExpect(jsonPath("$.errorCode").value(BankingErrorCodes.INVALID_AMOUNT))
                .andExpect(jsonPath("$.message").value(BankingErrorCodes.MSG_INVALID_AMOUNT));
    }

    @Test
    void missingCustomerProfileReturns404() throws Exception {
        User orphanCustomer = userRepository.save(
                new User("orphan_customer", passwordEncoder.encode("secret123"), User.Role.CUSTOMER));
        try {
            String orphanToken = jwtService.generateToken(orphanCustomer);
            mockMvc.perform(get("/customer/balance")
                            .header(HttpHeaders.AUTHORIZATION, "Bearer " + orphanToken))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.status").value("ERROR"))
                    .andExpect(jsonPath("$.message").value("Customer profile not found"));
        } finally {
            userRepository.delete(orphanCustomer);
        }
    }

    // --- Customer Withdrawal API tests ---

    @Test
    void customerCanWithdrawSuccessfullyAndAppearsInHistory() throws Exception {
        String aliceToken = loginAndGetToken("alice", "password123");

        // Top-up first, then withdraw, to verify both appear in customer history
        mockMvc.perform(post("/customer/topup")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + aliceToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new TopUpRequest("4111111111111234", new BigDecimal("100")))))
                .andExpect(status().isOk());

        mockMvc.perform(post("/customer/withdraw")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + aliceToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new WithdrawRequest("4111111111111234", new BigDecimal("500"), "1234"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("SUCCESS"))
                .andExpect(jsonPath("$.message").value(BankingErrorCodes.MSG_WITHDRAW_SUCCESS))
                .andExpect(jsonPath("$.transactionId").isNumber())
                .andExpect(jsonPath("$.amount").value(500.00))
                .andExpect(jsonPath("$.balance").value(1100.00));

        Card aliceCard = cardRepository.findByCardNumber("4111111111111234").orElseThrow();
        assertThat(aliceCard.getBalance()).isEqualByComparingTo("1100.00");

        mockMvc.perform(get("/customer/transactions")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + aliceToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].type").value("WITHDRAW"))
                .andExpect(jsonPath("$[0].status").value("SUCCESS"))
                .andExpect(jsonPath("$[1].type").value("TOPUP"));
    }

    @Test
    void customerWithdrawalWithInsufficientBalanceOrIncorrectPinIsDeclinedAndBalanceUnchanged() throws Exception {
        String bobToken = loginAndGetToken("bob", "password123");

        // Insufficient balance (Bob has 500.00)
        mockMvc.perform(post("/customer/withdraw")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + bobToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new WithdrawRequest("4111111111115678", new BigDecimal("1000"), "9876"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("DECLINED"))
                .andExpect(jsonPath("$.errorCode").value(BankingErrorCodes.INSUFFICIENT_BALANCE))
                .andExpect(jsonPath("$.message").value(BankingErrorCodes.MSG_INSUFFICIENT_BALANCE));

        // Incorrect PIN
        mockMvc.perform(post("/customer/withdraw")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + bobToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new WithdrawRequest("4111111111115678", new BigDecimal("100"), "0000"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("DECLINED"))
                .andExpect(jsonPath("$.errorCode").value(BankingErrorCodes.INCORRECT_PIN))
                .andExpect(jsonPath("$.message").value(BankingErrorCodes.MSG_INCORRECT_PIN));

        Card bobCard = cardRepository.findByCardNumber("4111111111115678").orElseThrow();
        assertThat(bobCard.getBalance()).isEqualByComparingTo("500.00");
        assertThat(transactionRepository.findByCardOrderByTimestampDesc(bobCard)).hasSize(2);
    }

    @Test
    void customerWithdrawalWithZeroOrNegativeAmountReturnsBadRequest() throws Exception {
        String aliceToken = loginAndGetToken("alice", "password123");

        mockMvc.perform(post("/customer/withdraw")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + aliceToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new WithdrawRequest("4111111111111234", BigDecimal.ZERO, "1234"))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value("ERROR"))
                .andExpect(jsonPath("$.errorCode").value(BankingErrorCodes.INVALID_AMOUNT))
                .andExpect(jsonPath("$.message").value(BankingErrorCodes.MSG_INVALID_AMOUNT));

        mockMvc.perform(post("/customer/withdraw")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + aliceToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new WithdrawRequest("4111111111111234", new BigDecimal("-50"), "1234"))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value("ERROR"))
                .andExpect(jsonPath("$.errorCode").value(BankingErrorCodes.INVALID_AMOUNT))
                .andExpect(jsonPath("$.message").value(BankingErrorCodes.MSG_INVALID_AMOUNT));
    }

    @Test
    void customerWithdrawalSecurityAndIsolationChecks() throws Exception {
        // Unauthenticated -> 401
        mockMvc.perform(post("/customer/withdraw")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"cardNumber\":\"4111111111111234\",\"amount\":100,\"pin\":\"1234\"}"))
                .andExpect(status().isUnauthorized());

        // ADMIN -> 403 Forbidden
        String adminToken = loginAndGetToken("admin", "admin123");
        mockMvc.perform(post("/customer/withdraw")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"cardNumber\":\"4111111111111234\",\"amount\":100,\"pin\":\"1234\"}"))
                .andExpect(status().isForbidden());

        // Alice attempting to withdraw using Bob's cardNumber is rejected with 403 and leaves both balances unchanged
        String aliceToken = loginAndGetToken("alice", "password123");
        mockMvc.perform(post("/customer/withdraw")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + aliceToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new WithdrawRequest("4111111111115678", new BigDecimal("100"), "9876"))))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.errorCode").value(BankingErrorCodes.CARD_UNAUTHORIZED))
                .andExpect(jsonPath("$.message").value(BankingErrorCodes.MSG_CARD_UNAUTHORIZED));

        assertThat(cardRepository.findByCardNumber("4111111111111234").orElseThrow().getBalance())
                .isEqualByComparingTo("1500.00");
        assertThat(cardRepository.findByCardNumber("4111111111115678").orElseThrow().getBalance())
                .isEqualByComparingTo("500.00");
    }

    @Test
    void customerPortalCardRangeAndValidationChecksThroughSystem1() throws Exception {
        String aliceToken = loginAndGetToken("alice", "password123");

        // Unsupported card starting with 5 (Top-Up) -> DECLINED by System 1
        mockMvc.perform(post("/customer/topup")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + aliceToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new TopUpRequest("5111111111111234", new BigDecimal("100")))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("DECLINED"))
                .andExpect(jsonPath("$.errorCode").value(BankingErrorCodes.CARD_NOT_SUPPORTED))
                .andExpect(jsonPath("$.message").value(BankingErrorCodes.MSG_UNSUPPORTED_CARD));

        // Unsupported card starting with 6 (Withdraw) -> DECLINED by System 1
        mockMvc.perform(post("/customer/withdraw")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + aliceToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new WithdrawRequest("6111111111111234", new BigDecimal("100"), "1234"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("DECLINED"))
                .andExpect(jsonPath("$.errorCode").value(BankingErrorCodes.CARD_NOT_SUPPORTED))
                .andExpect(jsonPath("$.message").value(BankingErrorCodes.MSG_UNSUPPORTED_CARD));

        // Invalid card length -> 400 Bad Request
        mockMvc.perform(post("/customer/topup")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + aliceToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new TopUpRequest("4111", new BigDecimal("100")))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value("ERROR"))
                .andExpect(jsonPath("$.errorCode").value(BankingErrorCodes.INVALID_CARD_FORMAT))
                .andExpect(jsonPath("$.message").value(BankingErrorCodes.MSG_INVALID_CARD_FORMAT));

        // Empty card number -> 400 Bad Request
        mockMvc.perform(post("/customer/withdraw")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + aliceToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new WithdrawRequest("", new BigDecimal("100"), "1234"))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value("ERROR"))
                .andExpect(jsonPath("$.errorCode").value(BankingErrorCodes.INVALID_CARD_FORMAT))
                .andExpect(jsonPath("$.message").value(BankingErrorCodes.MSG_INVALID_CARD_FORMAT));

        // Both declined unsupported-card transactions appear in Admin Transaction Overview
        String adminToken = loginAndGetToken("admin", "admin123");
        mockMvc.perform(get("/admin/transactions")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].status").value("DECLINED"))
                .andExpect(jsonPath("$[0].reason").value(BankingErrorCodes.MSG_UNSUPPORTED_CARD))
                .andExpect(jsonPath("$[1].status").value("DECLINED"))
                .andExpect(jsonPath("$[1].reason").value(BankingErrorCodes.MSG_UNSUPPORTED_CARD));
    }

    @Test
    void concurrentCustomerWithdrawalsCannotOverdrawAccount() throws Exception {
        // Bob starts with 500.00; 5 concurrent 200.00 withdrawals -> only 2 succeed, leaving 100.00.
        int threadCount = 5;
        ExecutorService executor = Executors.newFixedThreadPool(threadCount);
        CountDownLatch readyLatch = new CountDownLatch(threadCount);
        CountDownLatch startLatch = new CountDownLatch(1);
        List<Future<BankingResponse>> futures = new ArrayList<>();

        for (int i = 0; i < threadCount; i++) {
            futures.add(executor.submit(() -> {
                readyLatch.countDown();
                startLatch.await();
                return customerService.withdraw("bob", new WithdrawRequest("4111111111115678", new BigDecimal("200"), "9876"));
            }));
        }

        readyLatch.await();
        startLatch.countDown();

        int successCount = 0;
        int declinedCount = 0;
        for (Future<BankingResponse> future : futures) {
            BankingResponse response = future.get();
            if ("SUCCESS".equals(response.getStatus())) {
                successCount++;
            } else if ("DECLINED".equals(response.getStatus())) {
                declinedCount++;
            }
        }
        executor.shutdown();

        assertThat(successCount).isEqualTo(2);
        assertThat(declinedCount).isEqualTo(3);
        assertThat(cardRepository.findByCardNumber("4111111111115678").orElseThrow().getBalance())
                .isEqualByComparingTo("100.00");
    }

    private String loginAndGetToken(String username, String password) throws Exception {
        MvcResult result = mockMvc.perform(post("/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new LoginRequest(username, password))))
                .andExpect(status().isOk())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString()).get("token").asText();
    }
}
