package com.banking.customer.controller;

import com.banking.customer.dto.CustomerBalanceResponse;
import com.banking.customer.dto.TopUpRequest;
import com.banking.customer.dto.WithdrawRequest;
import com.banking.customer.service.CustomerService;
import com.banking.dto.TransactionRecordResponse;
import com.banking.system2.dto.BankingResponse;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Customer self-service REST endpoints (CUSTOMER role only).
 * Always derives the customer identity from the authenticated JWT principal.
 */
@RestController
@RequestMapping("/customer")
@PreAuthorize("hasRole('CUSTOMER')")
public class CustomerController {

    private final CustomerService customerService;

    public CustomerController(CustomerService customerService) {
        this.customerService = customerService;
    }

    @GetMapping("/balance")
    public ResponseEntity<CustomerBalanceResponse> getBalance(Authentication authentication) {
        return ResponseEntity.ok(customerService.getBalance(authentication.getName()));
    }

    @GetMapping("/transactions")
    public ResponseEntity<List<TransactionRecordResponse>> getTransactions(Authentication authentication) {
        return ResponseEntity.ok(customerService.getTransactions(authentication.getName()));
    }

    @PostMapping("/topup")
    public ResponseEntity<BankingResponse> topUp(
            Authentication authentication,
            @RequestBody TopUpRequest request) {
        return ResponseEntity.ok(customerService.topUp(authentication.getName(), request));
    }

    @PostMapping("/withdraw")
    public ResponseEntity<BankingResponse> withdraw(
            Authentication authentication,
            @RequestBody WithdrawRequest request) {
        return ResponseEntity.ok(customerService.withdraw(authentication.getName(), request));
    }
}
