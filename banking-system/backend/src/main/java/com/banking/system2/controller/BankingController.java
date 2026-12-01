package com.banking.system2.controller;

import com.banking.system2.dto.BankingRequest;
import com.banking.system2.dto.BankingResponse;
import com.banking.system2.service.BankingService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

/**
 * Banking Core (System 2) REST controller exposing the /process endpoint.
 * Protected from public/customer direct access; internal flows invoke BankingService directly.
 */
@RestController
@PreAuthorize("hasRole('ADMIN')")
public class BankingController {

    private final BankingService bankingService;

    public BankingController(BankingService bankingService) {
        this.bankingService = bankingService;
    }

    @PostMapping("/process")
    public ResponseEntity<BankingResponse> processTransaction(@RequestBody BankingRequest request) {
        BankingResponse response = bankingService.process(request);
        return ResponseEntity.ok(response);
    }
}
