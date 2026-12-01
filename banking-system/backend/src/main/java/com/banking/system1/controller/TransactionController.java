package com.banking.system1.controller;

import com.banking.system1.dto.TransactionRequest;
import com.banking.system1.service.TransactionService;
import com.banking.system2.dto.BankingResponse;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

/**
 * Transaction Gateway (System 1) REST controller exposing the /transaction endpoint.
 * Protected for ADMIN/trusted gateway invocation; customers use /customer/topup.
 */
@RestController
@PreAuthorize("hasRole('ADMIN')")
public class TransactionController {

    private final TransactionService transactionService;

    public TransactionController(TransactionService transactionService) {
        this.transactionService = transactionService;
    }

    @PostMapping("/transaction")
    public ResponseEntity<BankingResponse> submitTransaction(@RequestBody TransactionRequest request) {
        BankingResponse response = transactionService.handleTransaction(request);
        return ResponseEntity.ok(response);
    }
}
