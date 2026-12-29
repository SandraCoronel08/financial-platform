package com.financialplatform.transaction;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import com.financialplatform.account.Account;
import com.financialplatform.account.AccountService;
import com.financialplatform.audit.AuditService;
import com.financialplatform.shared.BusinessRuleException;
import com.financialplatform.shared.ConflictException;
import com.financialplatform.shared.NotFoundException;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
class TransactionService {

    /** {@code replayed} indica que la clave ya se había usado y no se registró nada nuevo. */
    record Result(AccountTransaction transaction, boolean replayed) {
    }

    private final TransactionRepository transactions;
    private final AccountService accounts;
    private final AuditService audit;
    private final ApplicationEventPublisher events;

    TransactionService(TransactionRepository transactions, AccountService accounts, AuditService audit,
                       ApplicationEventPublisher events) {
        this.transactions = transactions;
        this.accounts = accounts;
        this.audit = audit;
        this.events = events;
    }

    @Transactional
    public Result register(UUID accountId, String idempotencyKey, TransactionDetails details) {
        // El bloqueo va primero: así un reintento simultáneo espera y encuentra el movimiento ya registrado.
        Account account = accounts.lock(accountId);

        Optional<AccountTransaction> existing = transactions.findByIdempotencyKey(idempotencyKey);
        if (existing.isPresent()) {
            if (!existing.get().matches(accountId, details)) {
                throw new ConflictException("La clave de idempotencia ya se usó con otros datos");
            }
            return new Result(existing.get(), true);
        }

        if (account.getStatus() != Account.Status.ACTIVE) {
            throw new BusinessRuleException("La cuenta no está activa");
        }
        if (!account.getCurrency().equals(details.currency())) {
            throw new BusinessRuleException("La moneda no coincide con la de la cuenta");
        }
        BigDecimal balanceBefore = account.getBalance();
        switch (details.direction()) {
            case CREDIT -> account.credit(details.amount());
            case DEBIT -> account.debit(details.amount());
        }

        AccountTransaction transaction = transactions.save(
                new AccountTransaction(accountId, details, account.getBalance(), idempotencyKey));
        audit.record("TRANSACTION_REGISTERED", "transaction", transaction.getId());
        events.publishEvent(new TransactionRegistered(transaction.getId(), accountId, balanceBefore, details));
        return new Result(transaction, false);
    }

    public AccountTransaction get(UUID id) {
        return transactions.findById(id).orElseThrow(() -> new NotFoundException("Transacción no encontrada"));
    }

    /**
     * Sin {@code until}, ordena por registro para que los saldos resultantes sean consecutivos.
     * Con {@code until}, ordena por fecha de la operación, igual que las ventanas del motor de fraude.
     */
    public Page<AccountTransaction> history(UUID accountId, Instant until, int page, int size) {
        accounts.get(accountId);
        if (until == null) {
            return transactions.findByAccountId(accountId, PageRequest.of(page, size, newestFirst("createdAt", "id")));
        }
        return transactions.findByAccountIdAndOccurredAtLessThanEqual(accountId, until,
                PageRequest.of(page, size, newestFirst("occurredAt", "createdAt", "id")));
    }

    private static Sort newestFirst(String... properties) {
        return Sort.by(Sort.Direction.DESC, properties);
    }
}
