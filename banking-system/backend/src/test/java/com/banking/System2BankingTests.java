package com.banking;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.banking.exception.BankingErrorCodes;
import com.banking.model.Card;
import com.banking.model.Transaction;
import com.banking.model.Transaction.TransactionStatus;
import com.banking.repository.CardRepository;
import com.banking.repository.TransactionRepository;
import com.banking.system2.dto.BankingRequest;
import com.banking.system2.dto.BankingResponse;
import com.banking.system2.service.BankingService;
import com.fasterxml.jackson.databind.ObjectMapper;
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
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
@WithMockUser(roles = "ADMIN")
class System2BankingTests {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private CardRepository cardRepository;

    @Autowired
    private TransactionRepository transactionRepository;

    @Autowired
    private BankingService bankingService;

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

    @Test
    void processEndpointShouldWithdrawSuccessfully() throws Exception {
        BankingRequest request = new BankingRequest("4111111111111234", "1234", new BigDecimal("500"), "withdraw");

        mockMvc.perform(post("/process")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("SUCCESS"))
                .andExpect(jsonPath("$.message").value(BankingErrorCodes.MSG_WITHDRAW_SUCCESS))
                .andExpect(jsonPath("$.transactionId").isNumber())
                .andExpect(jsonPath("$.amount").value(500.00))
                .andExpect(jsonPath("$.balance").value(1000.00));

        Card updatedCard = cardRepository.findByCardNumber("4111111111111234").orElseThrow();
        assertThat(updatedCard.getBalance()).isEqualByComparingTo("1000.00");
    }

    @Test
    void processEndpointShouldTopupSuccessfully() throws Exception {
        BankingRequest request = new BankingRequest("4111111111115678", "9876", new BigDecimal("250"), "topup");

        mockMvc.perform(post("/process")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("SUCCESS"))
                .andExpect(jsonPath("$.message").value(BankingErrorCodes.MSG_TOPUP_SUCCESS))
                .andExpect(jsonPath("$.balance").value(750.00));
    }

    @Test
    void processEndpointShouldDeclineInvalidCardAndIncorrectPinAndInsufficientBalance() throws Exception {
        // Unknown card
        BankingRequest unknownCard = new BankingRequest("4999999999999999", "1234", new BigDecimal("100"), "withdraw");
        mockMvc.perform(post("/process")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(unknownCard)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("DECLINED"))
                .andExpect(jsonPath("$.errorCode").value(BankingErrorCodes.INVALID_CARD))
                .andExpect(jsonPath("$.message").value(BankingErrorCodes.MSG_INVALID_CARD));

        // Incorrect PIN
        BankingRequest wrongPin = new BankingRequest("4111111111111234", "0000", new BigDecimal("100"), "withdraw");
        mockMvc.perform(post("/process")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(wrongPin)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("DECLINED"))
                .andExpect(jsonPath("$.errorCode").value(BankingErrorCodes.INCORRECT_PIN))
                .andExpect(jsonPath("$.message").value(BankingErrorCodes.MSG_INCORRECT_PIN));

        // Insufficient balance
        BankingRequest overBalance = new BankingRequest("4111111111115678", "9876", new BigDecimal("900"), "withdraw");
        mockMvc.perform(post("/process")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(overBalance)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("DECLINED"))
                .andExpect(jsonPath("$.errorCode").value(BankingErrorCodes.INSUFFICIENT_BALANCE))
                .andExpect(jsonPath("$.message").value(BankingErrorCodes.MSG_INSUFFICIENT_BALANCE));

        List<Transaction> saved = transactionRepository.findAll();
        assertThat(saved).hasSize(3);
        assertThat(saved).allMatch(tx -> tx.getStatus() == TransactionStatus.DECLINED);
    }

    @Test
    void concurrentWithdrawalsShouldNotOverdrawCard() throws Exception {
        // Bob starts with 500.00; 5 threads each try to withdraw 200.00 concurrently.
        // Only 2 withdrawals (400.00 total) can succeed, leaving 100.00.
        int threadCount = 5;
        ExecutorService executor = Executors.newFixedThreadPool(threadCount);
        CountDownLatch readyLatch = new CountDownLatch(threadCount);
        CountDownLatch startLatch = new CountDownLatch(1);
        List<Future<BankingResponse>> futures = new ArrayList<>();

        for (int i = 0; i < threadCount; i++) {
            futures.add(executor.submit(() -> {
                readyLatch.countDown();
                startLatch.await();
                return bankingService.process(
                        new BankingRequest("4111111111115678", "9876", new BigDecimal("200"), "withdraw"));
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

        Card bobCard = cardRepository.findByCardNumber("4111111111115678").orElseThrow();
        assertThat(bobCard.getBalance()).isEqualByComparingTo("100.00");
    }
}
