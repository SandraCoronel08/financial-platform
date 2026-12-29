package com.financialplatform.transaction;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

interface TransactionRepository extends JpaRepository<AccountTransaction, UUID> {

    Optional<AccountTransaction> findByIdempotencyKey(String idempotencyKey);

    Page<AccountTransaction> findByAccountId(UUID accountId, Pageable pageable);

    Page<AccountTransaction> findByAccountIdAndOccurredAtLessThanEqual(UUID accountId, Instant until, Pageable pageable);
}
