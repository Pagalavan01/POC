package com.banking.system2.service;

import com.banking.exception.BankingErrorCodes;
import com.banking.exception.InvalidRequestException;
import com.banking.exception.ResourceNotFoundException;
import com.banking.model.Card;
import com.banking.model.Transaction;
import com.banking.model.Transaction.TransactionStatus;
import com.banking.model.Transaction.TransactionType;
import com.banking.repository.CardRepository;
import com.banking.repository.TransactionRepository;
import com.banking.system2.dto.BankingRequest;
import com.banking.system2.dto.BankingResponse;
import java.math.BigDecimal;
import java.math.RoundingMode;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Banking Core (System 2) service that authenticates cards/PINs,
 * applies balance updates under a database write lock, and persists transaction records.
 */
@Service
public class BankingService {

    private final CardRepository cardRepository;
    private final TransactionRepository transactionRepository;
    private final PinHashService pinHashService;

    public BankingService(
            CardRepository cardRepository,
            TransactionRepository transactionRepository,
            PinHashService pinHashService) {
        this.cardRepository = cardRepository;
        this.transactionRepository = transactionRepository;
        this.pinHashService = pinHashService;
    }

    /**
     * Processes a withdrawal or top-up request atomically.
     * Uses pessimistic row locking on the Card to prevent concurrent overdraws.
     * Declined banking operations return a DECLINED response instead of throwing,
     * so the declined Transaction audit record is committed while the balance stays unchanged.
     */
    @Transactional
    public BankingResponse process(BankingRequest request) {
        validateBasicFields(request);

        String cardNumber = request.getCardNumber().trim();
        TransactionType txType = parseTransactionType(request.getType());
        BigDecimal amount = request.getAmount().setScale(2, RoundingMode.HALF_UP);

        // Lock the card row for update so concurrent transactions serialize safely
        Card card = cardRepository.findByCardNumberForUpdate(cardNumber).orElse(null);
        if (card == null) {
            saveDeclinedTransaction(
                    null, Card.maskCardNumber(cardNumber), txType, amount, BankingErrorCodes.MSG_INVALID_CARD);
            return BankingResponse.declined(BankingErrorCodes.INVALID_CARD, BankingErrorCodes.MSG_INVALID_CARD);
        }

        // Authenticate PIN using SHA-256 constant-time verification
        if (!pinHashService.verifyPin(request.getPin(), card.getPinHash())) {
            saveDeclinedTransaction(
                    card, card.getMaskedCardNumber(), txType, amount, BankingErrorCodes.MSG_INCORRECT_PIN);
            return BankingResponse.declined(BankingErrorCodes.INCORRECT_PIN, BankingErrorCodes.MSG_INCORRECT_PIN);
        }

        // Execute WITHDRAW or TOPUP
        if (txType == TransactionType.WITHDRAW) {
            if (card.getBalance().compareTo(amount) < 0) {
                saveDeclinedTransaction(
                        card, card.getMaskedCardNumber(), txType, amount, BankingErrorCodes.MSG_INSUFFICIENT_BALANCE);
                return BankingResponse.declined(
                        BankingErrorCodes.INSUFFICIENT_BALANCE, BankingErrorCodes.MSG_INSUFFICIENT_BALANCE);
            }
            BigDecimal updatedBalance = card.getBalance().subtract(amount);
            card.setBalance(updatedBalance);
            cardRepository.save(card);

            Transaction savedTx = transactionRepository.save(
                    new Transaction(card, card.getMaskedCardNumber(), txType, amount, TransactionStatus.SUCCESS,
                            BankingErrorCodes.MSG_WITHDRAW_SUCCESS));
            return BankingResponse.success(
                    BankingErrorCodes.MSG_WITHDRAW_SUCCESS, savedTx.getId(), amount, updatedBalance);
        }

        // TOPUP
        return applyTopUp(card, amount);
    }

    /**
     * Processes an authenticated customer top-up without requiring a PIN re-entry,
     * preserving the same card-range rule, row locking, BigDecimal math, and transaction audit trail.
     */
    @Transactional
    public BankingResponse processAuthenticatedTopUp(String cardNumber, BigDecimal rawAmount) {
        if (isBlank(cardNumber)) {
            throw new InvalidRequestException(
                    BankingErrorCodes.INVALID_CARD_FORMAT, BankingErrorCodes.MSG_INVALID_CARD_FORMAT);
        }
        if (rawAmount == null || rawAmount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new InvalidRequestException(
                    BankingErrorCodes.INVALID_AMOUNT, BankingErrorCodes.MSG_INVALID_AMOUNT);
        }

        String trimmedCardNumber = cardNumber.trim();
        BigDecimal amount = rawAmount.setScale(2, RoundingMode.HALF_UP);

        if (!trimmedCardNumber.startsWith("4")) {
            saveDeclinedTransaction(
                    null, Card.maskCardNumber(trimmedCardNumber), TransactionType.TOPUP, amount,
                    BankingErrorCodes.MSG_UNSUPPORTED_CARD);
            return BankingResponse.declined(
                    BankingErrorCodes.CARD_NOT_SUPPORTED, BankingErrorCodes.MSG_UNSUPPORTED_CARD);
        }

        Card card = cardRepository.findByCardNumberForUpdate(trimmedCardNumber)
                .orElseThrow(() -> new ResourceNotFoundException(
                        BankingErrorCodes.INVALID_CARD, BankingErrorCodes.MSG_INVALID_CARD));

        return applyTopUp(card, amount);
    }

    private BankingResponse applyTopUp(Card card, BigDecimal amount) {
        BigDecimal updatedBalance = card.getBalance().add(amount);
        card.setBalance(updatedBalance);
        cardRepository.save(card);

        Transaction savedTx = transactionRepository.save(
                new Transaction(card, card.getMaskedCardNumber(), TransactionType.TOPUP, amount,
                        TransactionStatus.SUCCESS, BankingErrorCodes.MSG_TOPUP_SUCCESS));
        return BankingResponse.success(
                BankingErrorCodes.MSG_TOPUP_SUCCESS, savedTx.getId(), amount, updatedBalance);
    }

    /**
     * Records a declined transaction attempt rejected before card lookup (e.g., unsupported card range).
     */
    @Transactional
    public void recordDeclinedAttempt(String cardNumber, String type, BigDecimal amount, String reason) {
        TransactionType txType = parseTransactionType(type);
        BigDecimal normalizedAmount = amount.setScale(2, RoundingMode.HALF_UP);
        saveDeclinedTransaction(null, Card.maskCardNumber(cardNumber), txType, normalizedAmount, reason);
    }

    /**
     * Validates required request fields, positive amount, and supported transaction type.
     */
    public void validateBasicFields(BankingRequest request) {
        if (request == null) {
            throw new InvalidRequestException(
                    BankingErrorCodes.GATEWAY_VALIDATION_FAILED, BankingErrorCodes.MSG_GATEWAY_VALIDATION_FAILED);
        }
        if (isBlank(request.getCardNumber())) {
            throw new InvalidRequestException(
                    BankingErrorCodes.INVALID_CARD_FORMAT, BankingErrorCodes.MSG_INVALID_CARD_FORMAT);
        }
        if (isBlank(request.getPin())) {
            throw new InvalidRequestException(
                    BankingErrorCodes.GATEWAY_VALIDATION_FAILED, BankingErrorCodes.MSG_GATEWAY_VALIDATION_FAILED);
        }
        if (request.getAmount() == null || request.getAmount().compareTo(BigDecimal.ZERO) <= 0) {
            throw new InvalidRequestException(
                    BankingErrorCodes.INVALID_AMOUNT, BankingErrorCodes.MSG_INVALID_AMOUNT);
        }
        if (isBlank(request.getType())) {
            throw new InvalidRequestException(
                    BankingErrorCodes.GATEWAY_VALIDATION_FAILED, BankingErrorCodes.MSG_GATEWAY_VALIDATION_FAILED);
        }
        parseTransactionType(request.getType());
    }

    private TransactionType parseTransactionType(String type) {
        String normalized = type.trim().toUpperCase();
        if ("WITHDRAW".equals(normalized)) {
            return TransactionType.WITHDRAW;
        }
        if ("TOPUP".equals(normalized)) {
            return TransactionType.TOPUP;
        }
        throw new InvalidRequestException(
                BankingErrorCodes.GATEWAY_VALIDATION_FAILED, BankingErrorCodes.MSG_GATEWAY_VALIDATION_FAILED);
    }

    private void saveDeclinedTransaction(
            Card card, String maskedCardNumber, TransactionType type, BigDecimal amount, String reason) {
        transactionRepository.save(
                new Transaction(card, maskedCardNumber, type, amount, TransactionStatus.DECLINED, reason));
    }

    private boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}
