package com.banking.customer.service;

import com.banking.customer.dto.CustomerBalanceResponse;
import com.banking.customer.dto.TopUpRequest;
import com.banking.customer.dto.WithdrawRequest;
import com.banking.dto.TransactionRecordResponse;
import com.banking.exception.BankingErrorCodes;
import com.banking.exception.InvalidRequestException;
import com.banking.exception.ResourceNotFoundException;
import com.banking.model.Card;
import com.banking.model.Customer;
import com.banking.model.User;
import com.banking.repository.CardRepository;
import com.banking.repository.CustomerRepository;
import com.banking.repository.TransactionRepository;
import com.banking.repository.UserRepository;
import com.banking.system1.service.TransactionService;
import com.banking.system2.dto.BankingResponse;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Handles authenticated CUSTOMER self-service operations:
 * viewing own balance, viewing own transaction history, and routing per-transaction
 * top-ups and withdrawals through System 1 (TransactionService) to System 2.
 */
@Service
public class CustomerService {

    private final UserRepository userRepository;
    private final CustomerRepository customerRepository;
    private final CardRepository cardRepository;
    private final TransactionRepository transactionRepository;
    private final TransactionService transactionService;

    public CustomerService(
            UserRepository userRepository,
            CustomerRepository customerRepository,
            CardRepository cardRepository,
            TransactionRepository transactionRepository,
            TransactionService transactionService) {
        this.userRepository = userRepository;
        this.customerRepository = customerRepository;
        this.cardRepository = cardRepository;
        this.transactionRepository = transactionRepository;
        this.transactionService = transactionService;
    }

    @Transactional(readOnly = true)
    public CustomerBalanceResponse getBalance(String username) {
        Card primaryCard = getPrimaryCardForUsername(username);
        return new CustomerBalanceResponse(primaryCard.getBalance(), primaryCard.getMaskedCardNumber());
    }

    @Transactional(readOnly = true)
    public List<TransactionRecordResponse> getTransactions(String username) {
        Customer customer = getCustomerByUsername(username);
        List<Card> cards = cardRepository.findByCustomer(customer);
        if (cards.isEmpty()) {
            throw new ResourceNotFoundException("No card found for customer");
        }
        return transactionRepository.findByCardInOrderByTimestampDescIdDesc(cards).stream()
                .map(TransactionRecordResponse::from)
                .toList();
    }

    /**
     * Validates card ownership when the entered card exists in the system,
     * then routes the top-up through System 1 (card-range check) to System 2.
     */
    public BankingResponse topUp(String username, TopUpRequest request) {
        if (request == null) {
            throw new InvalidRequestException(
                    BankingErrorCodes.GATEWAY_VALIDATION_FAILED, BankingErrorCodes.MSG_GATEWAY_VALIDATION_FAILED);
        }
        if (request.getAmount() == null || request.getAmount().compareTo(BigDecimal.ZERO) <= 0) {
            throw new InvalidRequestException(
                    BankingErrorCodes.INVALID_AMOUNT, BankingErrorCodes.MSG_INVALID_AMOUNT);
        }
        assertCardNotOwnedByAnotherCustomer(username, request.getCardNumber());
        return transactionService.handleCustomerTopUp(request.getCardNumber(), request.getAmount());
    }

    /**
     * Validates card ownership when the entered card exists in the system,
     * then routes the withdrawal through System 1 (card-range check) to System 2 (PIN & balance).
     */
    public BankingResponse withdraw(String username, WithdrawRequest request) {
        if (request == null) {
            throw new InvalidRequestException(
                    BankingErrorCodes.GATEWAY_VALIDATION_FAILED, BankingErrorCodes.MSG_GATEWAY_VALIDATION_FAILED);
        }
        if (request.getAmount() == null || request.getAmount().compareTo(BigDecimal.ZERO) <= 0) {
            throw new InvalidRequestException(
                    BankingErrorCodes.INVALID_AMOUNT, BankingErrorCodes.MSG_INVALID_AMOUNT);
        }
        assertCardNotOwnedByAnotherCustomer(username, request.getCardNumber());
        return transactionService.handleCustomerWithdrawal(
                request.getCardNumber(), request.getPin(), request.getAmount());
    }

    private void assertCardNotOwnedByAnotherCustomer(String username, String rawCardNumber) {
        if (rawCardNumber == null || rawCardNumber.isBlank()) {
            return; // Let System 1 return the standard missing-card validation error
        }
        Customer authenticatedCustomer = getCustomerByUsername(username);
        Optional<Card> existingCard = cardRepository.findByCardNumber(rawCardNumber.trim());
        if (existingCard.isPresent()
                && !existingCard.get().getCustomer().getId().equals(authenticatedCustomer.getId())) {
            throw new AccessDeniedException(BankingErrorCodes.MSG_CARD_UNAUTHORIZED);
        }
    }

    private Customer getCustomerByUsername(String username) {
        User user = userRepository.findByUsername(username)
                .orElseThrow(() -> new ResourceNotFoundException("Authenticated user not found"));
        return customerRepository.findByUser(user)
                .orElseThrow(() -> new ResourceNotFoundException("Customer profile not found"));
    }

    private Card getPrimaryCardForUsername(String username) {
        Customer customer = getCustomerByUsername(username);
        List<Card> cards = cardRepository.findByCustomer(customer);
        if (cards.isEmpty()) {
            throw new ResourceNotFoundException("No card found for customer");
        }
        return cards.get(0);
    }
}
