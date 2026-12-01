package com.banking.system1.service;

import com.banking.exception.InvalidRequestException;
import com.banking.system1.dto.TransactionRequest;
import com.banking.system2.dto.BankingRequest;
import com.banking.system2.dto.BankingResponse;
import com.banking.system2.service.BankingService;
import java.math.BigDecimal;
import org.springframework.stereotype.Service;

/**
 * Transaction Gateway (System 1) service.
 * Performs initial gateway validation and card-range routing, then delegates
 * authenticated transaction processing to System 2 (BankingService).
 */
@Service
public class TransactionService {

    private final BankingService bankingService;

    public TransactionService(BankingService bankingService) {
        this.bankingService = bankingService;
    }

    /**
     * Validates incoming request fields and card range, declining unsupported
     * card ranges before forwarding valid requests to Banking Core (System 2).
     */
    public BankingResponse handleTransaction(TransactionRequest request) {
        BankingRequest bankingRequest = (request == null)
                ? null
                : new BankingRequest(
                        request.getCardNumber(),
                        request.getPin(),
                        request.getAmount(),
                        request.getType());

        // Step 1-3: Validate required fields, positive amount, and transaction type
        bankingService.validateBasicFields(bankingRequest);
        String trimmedCardNumber = validateCardNumberFormat(bankingRequest.getCardNumber());

        // Step 4-5: Enforce supported card range (must start with '4')
        if (!trimmedCardNumber.startsWith("4")) {
            bankingService.recordDeclinedAttempt(
                    trimmedCardNumber,
                    bankingRequest.getType(),
                    bankingRequest.getAmount(),
                    "Card range not supported");
            return BankingResponse.declined("Card range not supported");
        }

        // Step 6-7: Forward valid request to System 2 and return its response
        return bankingService.process(bankingRequest);
    }

    /**
     * Routes an authenticated customer top-up through System 1 card-range validation
     * before delegating to System 2 (BankingService).
     */
    public BankingResponse handleCustomerTopUp(String cardNumber, BigDecimal amount) {
        String trimmedCardNumber = validateCardNumberFormat(cardNumber);
        if (amount == null || amount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new InvalidRequestException("Amount must be greater than zero");
        }

        if (!trimmedCardNumber.startsWith("4")) {
            bankingService.recordDeclinedAttempt(
                    trimmedCardNumber, "TOPUP", amount, "Card range not supported");
            return BankingResponse.declined("Card range not supported");
        }

        return bankingService.processAuthenticatedTopUp(trimmedCardNumber, amount);
    }

    /**
     * Routes an authenticated customer withdrawal through System 1 card-range validation
     * before delegating to System 2 (BankingService) for PIN verification and debiting.
     */
    public BankingResponse handleCustomerWithdrawal(String cardNumber, String pin, BigDecimal amount) {
        String trimmedCardNumber = validateCardNumberFormat(cardNumber);
        if (amount == null || amount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new InvalidRequestException("Amount must be greater than zero");
        }
        if (pin == null || pin.isBlank()) {
            throw new InvalidRequestException("Missing required field: pin");
        }

        if (!trimmedCardNumber.startsWith("4")) {
            bankingService.recordDeclinedAttempt(
                    trimmedCardNumber, "WITHDRAW", amount, "Card range not supported");
            return BankingResponse.declined("Card range not supported");
        }

        return bankingService.process(new BankingRequest(trimmedCardNumber, pin, amount, "WITHDRAW"));
    }

    private String validateCardNumberFormat(String cardNumber) {
        if (cardNumber == null || cardNumber.isBlank()) {
            throw new InvalidRequestException("Missing required field: cardNumber");
        }
        String trimmed = cardNumber.trim();
        if (!trimmed.matches("\\d{16}")) {
            throw new InvalidRequestException("Card number must be exactly 16 digits");
        }
        return trimmed;
    }
}
