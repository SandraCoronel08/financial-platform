package com.financialplatform.account;

import java.math.BigDecimal;
import java.util.UUID;

import com.financialplatform.shared.BusinessRuleException;
import com.financialplatform.tenancy.TenantEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;

/** Solo el saldo es modificable: el rol de la aplicación no tiene permiso sobre las demás columnas. */
@Entity
public class Account extends TenantEntity {

    public enum Status {
        ACTIVE, BLOCKED, CLOSED
    }

    @Column(updatable = false)
    private UUID customerId;

    @Column(updatable = false)
    private String number;

    @Column(updatable = false)
    private String currency;

    @Column(precision = 19, scale = 4)
    private BigDecimal balance;

    @Enumerated(EnumType.STRING)
    @Column(updatable = false)
    private Status status;

    protected Account() {
    }

    Account(UUID customerId, String number, String currency) {
        this.customerId = customerId;
        this.number = number;
        this.currency = currency;
        this.balance = BigDecimal.ZERO.setScale(4);
        this.status = Status.ACTIVE;
    }

    /** Requiere tener la cuenta bloqueada; ver {@link AccountService#lock}. */
    public void credit(BigDecimal amount) {
        balance = balance.add(amount);
    }

    /** Requiere tener la cuenta bloqueada; ver {@link AccountService#lock}. */
    public void debit(BigDecimal amount) {
        if (balance.compareTo(amount) < 0) {
            throw new BusinessRuleException("Fondos insuficientes");
        }
        balance = balance.subtract(amount);
    }

    public UUID getCustomerId() {
        return customerId;
    }

    public String getNumber() {
        return number;
    }

    public String getCurrency() {
        return currency;
    }

    public BigDecimal getBalance() {
        return balance;
    }

    public Status getStatus() {
        return status;
    }
}
