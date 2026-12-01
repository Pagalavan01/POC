package com.banking.admin.controller;

import com.banking.dto.TransactionRecordResponse;
import com.banking.exception.InvalidRequestException;
import com.banking.repository.TransactionRepository;
import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Administrative REST endpoints (ADMIN role only).
 */
@RestController
@RequestMapping("/admin")
@PreAuthorize("hasRole('ADMIN')")
public class AdminController {

    private final TransactionRepository transactionRepository;

    public AdminController(TransactionRepository transactionRepository) {
        this.transactionRepository = transactionRepository;
    }

    /**
     * Returns all transactions ordered newest first, or a paginated Page when page/size are provided.
     */
    @GetMapping("/transactions")
    public ResponseEntity<?> getAllTransactions(
            @RequestParam(required = false) Integer page,
            @RequestParam(required = false) Integer size) {

        if (page == null && size == null) {
            List<TransactionRecordResponse> all = transactionRepository.findAllByOrderByTimestampDescIdDesc().stream()
                    .map(TransactionRecordResponse::from)
                    .toList();
            return ResponseEntity.ok(all);
        }

        int pageNumber = (page != null) ? page : 0;
        int pageSize = (size != null) ? size : 20;
        if (pageNumber < 0 || pageSize < 1 || pageSize > 100) {
            throw new InvalidRequestException("Invalid pagination parameters: page must be >= 0 and size between 1 and 100");
        }

        Page<TransactionRecordResponse> paged = transactionRepository
                .findAllByOrderByTimestampDescIdDesc(PageRequest.of(pageNumber, pageSize))
                .map(TransactionRecordResponse::from);
        return ResponseEntity.ok(paged);
    }
}
