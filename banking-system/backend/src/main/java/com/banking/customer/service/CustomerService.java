package com.banking.customer.service;

import com.banking.customer.dto.CustomerBalanceResponse;
import com.banking.customer.dto.TopUpRequest;
import com.banking.customer.dto.WithdrawRequest;
import com.banking.dto.TransactionRecordResponse;
import com.banking.exception.InvalidRequestException;
import com.banking.exception.ResourceNotFoundException;
import com.banking.model.Card;
import com.banking.model.Customer;
import com.banking.model.User;
import com.banking.repository.CardRepository;
import com.banking.repository.CustomerRepository;
import com.banking.repository.TransactionRepository;
import com.banking.repository.UserRepository;
import com.banking.system2.dto.BankingRequest;
import com.banking.system2.dto.BankingResponse;
import com.banking.system2.service.BankingService;
import java.math.BigDecimal;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Handles authenticated CUSTOMER self-service operations:
 * viewing own balance, viewing own transaction history, and topping up own card.
 */
@Service
public class CustomerService {

    private final UserRepository userRepository;
    private final CustomerRepository customerRepository;
    private final CardRepository cardRepository;
    private final TransactionRepository transactionRepository;
    private final BankingService bankingService;

    public CustomerService(
            UserRepository userRepository,
            CustomerRepository customerRepository,
            CardRepository cardRepository,
            TransactionRepository transactionRepository,
            BankingService bankingService) {
        this.userRepository = userRepository;
        this.customerRepository = customerRepository;
        this.cardRepository = cardRepository;
        this.transactionRepository = transactionRepository;
        this.bankingService = bankingService;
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

    public BankingResponse topUp(String username, TopUpRequest request) {
        if (request == null || request.getAmount() == null || request.getAmount().compareTo(BigDecimal.ZERO) <= 0) {
            throw new InvalidRequestException("Amount must be greater than zero");
        }
        Card primaryCard = getPrimaryCardForUsername(username);
        return bankingService.processAuthenticatedTopUp(primaryCard.getCardNumber(), request.getAmount());
    }

    /**
     * Resolves the authenticated customer's own card and delegates PIN verification,
     * pessimistic locking, balance deduction, and audit recording to System 2 (BankingService).
     */
    public BankingResponse withdraw(String username, WithdrawRequest request) {
        if (request == null || request.getAmount() == null || request.getAmount().compareTo(BigDecimal.ZERO) <= 0) {
            throw new InvalidRequestException("Amount must be greater than zero");
        }
        if (request.getPin() == null || request.getPin().isBlank()) {
            throw new InvalidRequestException("Missing required field: pin");
        }
        Card primaryCard = getPrimaryCardForUsername(username);
        return bankingService.process(
                new BankingRequest(primaryCard.getCardNumber(), request.getPin(), request.getAmount(), "WITHDRAW"));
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
