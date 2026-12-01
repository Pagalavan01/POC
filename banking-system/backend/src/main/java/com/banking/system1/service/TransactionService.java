package com.banking.system1.service;

import com.banking.system1.dto.TransactionRequest;
import com.banking.system2.dto.BankingRequest;
import com.banking.system2.dto.BankingResponse;
import com.banking.system2.service.BankingService;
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

        // Step 4-5: Enforce supported card range (must start with '4')
        String trimmedCardNumber = bankingRequest.getCardNumber().trim();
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
}
