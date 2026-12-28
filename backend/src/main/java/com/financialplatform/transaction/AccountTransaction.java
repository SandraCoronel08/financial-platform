package com.financialplatform.transaction;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Objects;
import java.util.UUID;

import com.financialplatform.tenancy.TenantEntity;
import com.financialplatform.transaction.TransactionDetails.Channel;
import com.financialplatform.transaction.TransactionDetails.Direction;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import org.hibernate.annotations.Immutable;

/** Movimiento inmutable: un error se corrige con un movimiento inverso. */
@Entity
@Immutable
@Table(name = "transaction")
class AccountTransaction extends TenantEntity {

    private UUID accountId;

    @Enumerated(EnumType.STRING)
    private Direction direction;

    @Column(precision = 19, scale = 4)
    private BigDecimal amount;

    private String currency;

    @Column(precision = 19, scale = 4)
    private BigDecimal balanceAfter;

    @Enumerated(EnumType.STRING)
    private Channel channel;

    private String counterparty;
    private String country;
    private Instant occurredAt;
    private String idempotencyKey;

    protected AccountTransaction() {
    }

    AccountTransaction(UUID accountId, TransactionDetails details, BigDecimal balanceAfter, String idempotencyKey) {
        this.accountId = accountId;
        this.direction = details.direction();
        this.amount = details.amount().setScale(4);
        this.currency = details.currency();
        this.balanceAfter = balanceAfter;
        this.channel = details.channel();
        this.counterparty = details.counterparty();
        this.country = details.country();
        this.occurredAt = details.occurredAt().truncatedTo(ChronoUnit.MICROS);
        this.idempotencyKey = idempotencyKey;
    }

    /** Indica si repetir la petición describe este mismo movimiento. */
    boolean matches(UUID accountId, TransactionDetails details) {
        return this.accountId.equals(accountId)
                && direction == details.direction()
                && amount.compareTo(details.amount()) == 0
                && currency.equals(details.currency())
                && channel == details.channel()
                && Objects.equals(counterparty, details.counterparty())
                && Objects.equals(country, details.country())
                && occurredAt.equals(details.occurredAt().truncatedTo(ChronoUnit.MICROS));
    }

    UUID getAccountId() {
        return accountId;
    }

    Direction getDirection() {
        return direction;
    }

    BigDecimal getAmount() {
        return amount;
    }

    String getCurrency() {
        return currency;
    }

    BigDecimal getBalanceAfter() {
        return balanceAfter;
    }

    Channel getChannel() {
        return channel;
    }

    String getCounterparty() {
        return counterparty;
    }

    String getCountry() {
        return country;
    }

    Instant getOccurredAt() {
        return occurredAt;
    }
}
