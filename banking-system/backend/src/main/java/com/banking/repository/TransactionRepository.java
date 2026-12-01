package com.banking.repository;

import com.banking.model.Card;
import com.banking.model.Transaction;
import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

/**
 * Spring Data JPA repository for Transaction entities.
 */
@Repository
public interface TransactionRepository extends JpaRepository<Transaction, Long> {

    List<Transaction> findByCardOrderByTimestampDesc(Card card);

    List<Transaction> findByCardIdOrderByTimestampDesc(Long cardId);

    List<Transaction> findByCardInOrderByTimestampDescIdDesc(List<Card> cards);

    List<Transaction> findAllByOrderByTimestampDescIdDesc();

    Page<Transaction> findAllByOrderByTimestampDescIdDesc(Pageable pageable);
}
