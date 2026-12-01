package com.banking.repository;

import com.banking.model.Card;
import com.banking.model.Customer;
import com.banking.security.CardEncryptionService;
import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

/**
 * Spring Data JPA repository for Card entities.
 */
@Repository
public interface CardRepository extends JpaRepository<Card, Long> {

    Optional<Card> findByCardNumberHash(String cardNumberHash);

    /**
     * Acquires a pessimistic write lock (SELECT ... FOR UPDATE) on the card row
     * so concurrent transactions serialize safely and cannot overdraw the balance.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT c FROM Card c WHERE c.cardNumberHash = :cardNumberHash")
    Optional<Card> findByCardNumberHashForUpdate(@Param("cardNumberHash") String cardNumberHash);

    default Optional<Card> findByCardNumber(String cardNumber) {
        return findByCardNumberHash(CardEncryptionService.hashCardNumber(cardNumber));
    }

    default Optional<Card> findByCardNumberForUpdate(String cardNumber) {
        return findByCardNumberHashForUpdate(CardEncryptionService.hashCardNumber(cardNumber));
    }

    List<Card> findByCustomer(Customer customer);

    List<Card> findByCustomerId(Long customerId);
}
