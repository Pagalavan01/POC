package com.banking;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.banking.model.Card;
import com.banking.model.Transaction;
import com.banking.model.Transaction.TransactionStatus;
import com.banking.model.Transaction.TransactionType;
import com.banking.repository.CardRepository;
import com.banking.repository.TransactionRepository;
import com.banking.system1.dto.TransactionRequest;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.math.BigDecimal;
import java.util.List;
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
class System1GatewayTests {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private CardRepository cardRepository;

    @Autowired
    private TransactionRepository transactionRepository;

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
    void successfulWithdrawalThroughGateway() throws Exception {
        TransactionRequest request = new TransactionRequest("4111111111111234", "1234", new BigDecimal("500"), "withdraw");

        mockMvc.perform(post("/transaction")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("SUCCESS"))
                .andExpect(jsonPath("$.message").value("Withdrawal successful"))
                .andExpect(jsonPath("$.transactionId").isNumber())
                .andExpect(jsonPath("$.amount").value(500.00))
                .andExpect(jsonPath("$.balance").value(1000.00));

        Card aliceCard = cardRepository.findByCardNumber("4111111111111234").orElseThrow();
        assertThat(aliceCard.getBalance()).isEqualByComparingTo("1000.00");

        List<Transaction> history = transactionRepository.findByCardOrderByTimestampDesc(aliceCard);
        assertThat(history).hasSize(1);
        Transaction tx = history.get(0);
        assertThat(tx.getType()).isEqualTo(TransactionType.WITHDRAW);
        assertThat(tx.getStatus()).isEqualTo(TransactionStatus.SUCCESS);
        assertThat(tx.getAmount()).isEqualByComparingTo("500.00");
        assertThat(tx.getMaskedCardNumber()).isEqualTo("**** **** **** 1234");
        assertThat(tx.getTimestamp()).isNotNull();
    }

    @Test
    void successfulTopupThroughGateway() throws Exception {
        TransactionRequest request = new TransactionRequest("4111111111115678", "9876", new BigDecimal("300"), "topup");

        mockMvc.perform(post("/transaction")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("SUCCESS"))
                .andExpect(jsonPath("$.message").value("Top-up successful"))
                .andExpect(jsonPath("$.transactionId").isNumber())
                .andExpect(jsonPath("$.amount").value(300.00))
                .andExpect(jsonPath("$.balance").value(800.00));

        Card bobCard = cardRepository.findByCardNumber("4111111111115678").orElseThrow();
        assertThat(bobCard.getBalance()).isEqualByComparingTo("800.00");
    }

    @Test
    void unsupportedCardRangeIsDeclinedAndRecordedWithoutFullCardNumber() throws Exception {
        TransactionRequest request = new TransactionRequest("5111111111119999", "1234", new BigDecimal("100"), "withdraw");

        mockMvc.perform(post("/transaction")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("DECLINED"))
                .andExpect(jsonPath("$.message").value("Card range not supported"));

        List<Transaction> all = transactionRepository.findAll();
        assertThat(all).hasSize(1);
        Transaction tx = all.get(0);
        assertThat(tx.getCard()).isNull();
        assertThat(tx.getStatus()).isEqualTo(TransactionStatus.DECLINED);
        assertThat(tx.getReason()).isEqualTo("Card range not supported");
        assertThat(tx.getMaskedCardNumber()).isEqualTo("**** **** **** 9999");
        assertThat(tx.getMaskedCardNumber()).doesNotContain("511111111111");
        assertThat(tx.getTimestamp()).isNotNull();
    }

    @Test
    void invalidCardIsDeclinedAndRecorded() throws Exception {
        TransactionRequest request = new TransactionRequest("4999999999998888", "1234", new BigDecimal("100"), "withdraw");

        mockMvc.perform(post("/transaction")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("DECLINED"))
                .andExpect(jsonPath("$.message").value("Invalid card number"));

        List<Transaction> all = transactionRepository.findAll();
        assertThat(all).hasSize(1);
        assertThat(all.get(0).getCard()).isNull();
        assertThat(all.get(0).getStatus()).isEqualTo(TransactionStatus.DECLINED);
        assertThat(all.get(0).getMaskedCardNumber()).isEqualTo("**** **** **** 8888");
    }

    @Test
    void incorrectPinIsDeclinedAndBalanceUnchanged() throws Exception {
        TransactionRequest request = new TransactionRequest("4111111111111234", "9999", new BigDecimal("200"), "withdraw");

        mockMvc.perform(post("/transaction")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("DECLINED"))
                .andExpect(jsonPath("$.message").value("Incorrect PIN"));

        Card aliceCard = cardRepository.findByCardNumber("4111111111111234").orElseThrow();
        assertThat(aliceCard.getBalance()).isEqualByComparingTo("1500.00");

        List<Transaction> history = transactionRepository.findByCardOrderByTimestampDesc(aliceCard);
        assertThat(history).hasSize(1);
        assertThat(history.get(0).getStatus()).isEqualTo(TransactionStatus.DECLINED);
        assertThat(history.get(0).getReason()).isEqualTo("Incorrect PIN");
    }

    @Test
    void insufficientBalanceIsDeclinedAndBalanceUnchanged() throws Exception {
        TransactionRequest request = new TransactionRequest("4111111111115678", "9876", new BigDecimal("1000"), "withdraw");

        mockMvc.perform(post("/transaction")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("DECLINED"))
                .andExpect(jsonPath("$.message").value("Insufficient balance"));

        Card bobCard = cardRepository.findByCardNumber("4111111111115678").orElseThrow();
        assertThat(bobCard.getBalance()).isEqualByComparingTo("500.00");

        List<Transaction> history = transactionRepository.findByCardOrderByTimestampDesc(bobCard);
        assertThat(history).hasSize(1);
        assertThat(history.get(0).getStatus()).isEqualTo(TransactionStatus.DECLINED);
        assertThat(history.get(0).getReason()).isEqualTo("Insufficient balance");
    }

    @Test
    void negativeAndZeroAmountsReturnBadRequest() throws Exception {
        TransactionRequest negative = new TransactionRequest("4111111111111234", "1234", new BigDecimal("-50"), "withdraw");
        mockMvc.perform(post("/transaction")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(negative)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value("ERROR"))
                .andExpect(jsonPath("$.message").value("Amount must be greater than zero"));

        TransactionRequest zero = new TransactionRequest("4111111111111234", "1234", BigDecimal.ZERO, "topup");
        mockMvc.perform(post("/transaction")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(zero)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value("ERROR"))
                .andExpect(jsonPath("$.message").value("Amount must be greater than zero"));

        assertThat(transactionRepository.count()).isZero();
    }

    @Test
    void invalidTransactionTypeReturnsBadRequest() throws Exception {
        TransactionRequest invalidType = new TransactionRequest("4111111111111234", "1234", new BigDecimal("100"), "transfer");

        mockMvc.perform(post("/transaction")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(invalidType)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value("ERROR"))
                .andExpect(jsonPath("$.message").value("Invalid transaction type. Allowed values: withdraw, topup"));
    }

    @Test
    void missingRequestFieldsReturnBadRequest() throws Exception {
        // Missing cardNumber
        mockMvc.perform(post("/transaction")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new TransactionRequest(null, "1234", new BigDecimal("100"), "withdraw"))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value("ERROR"))
                .andExpect(jsonPath("$.message").value("Missing required field: cardNumber"));

        // Missing pin
        mockMvc.perform(post("/transaction")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new TransactionRequest("4111111111111234", "", new BigDecimal("100"), "withdraw"))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value("ERROR"))
                .andExpect(jsonPath("$.message").value("Missing required field: pin"));

        // Missing amount
        mockMvc.perform(post("/transaction")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new TransactionRequest("4111111111111234", "1234", null, "withdraw"))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value("ERROR"))
                .andExpect(jsonPath("$.message").value("Missing required field: amount"));

        // Missing type
        mockMvc.perform(post("/transaction")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new TransactionRequest("4111111111111234", "1234", new BigDecimal("100"), null))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value("ERROR"))
                .andExpect(jsonPath("$.message").value("Missing required field: type"));
    }
}
