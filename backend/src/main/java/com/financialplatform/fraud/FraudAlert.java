package com.financialplatform.fraud;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;

import com.financialplatform.shared.BusinessRuleException;
import com.financialplatform.tenancy.TenantEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;

/** Marca una transacción para revisión humana; no la bloquea. Solo cambian los datos de la revisión. */
@Entity
class FraudAlert extends TenantEntity {

    enum Status {
        OPEN, IN_REVIEW, CONFIRMED, DISMISSED;

        boolean isFinal() {
            return this == CONFIRMED || this == DISMISSED;
        }
    }

    @Column(updatable = false)
    private UUID transactionId;

    @Column(updatable = false)
    private UUID accountId;

    @Column(updatable = false)
    private int riskScore;

    @Enumerated(EnumType.STRING)
    @Column(updatable = false)
    private RiskLevel riskLevel;

    @Enumerated(EnumType.STRING)
    private Status status;

    private UUID reviewedBy;
    private Instant reviewedAt;
    private String reviewNote;

    protected FraudAlert() {
    }

    FraudAlert(UUID transactionId, UUID accountId, int riskScore) {
        this.transactionId = transactionId;
        this.accountId = accountId;
        this.riskScore = riskScore;
        this.riskLevel = RiskLevel.of(riskScore);
        this.status = Status.OPEN;
    }

    /** OPEN pasa a IN_REVIEW o se resuelve; IN_REVIEW solo se resuelve; una alerta resuelta no cambia. */
    void review(Status next, String note, UUID reviewer) {
        if (next.ordinal() <= status.ordinal() || status.isFinal()) {
            throw new BusinessRuleException("La alerta no puede pasar de " + status + " a " + next);
        }
        if (next.isFinal() && (note == null || note.isBlank())) {
            throw new BusinessRuleException("Para resolver la alerta hay que justificarlo en una nota");
        }
        this.status = next;
        this.reviewNote = note;
        this.reviewedBy = reviewer;
        this.reviewedAt = Instant.now().truncatedTo(ChronoUnit.MICROS);
    }

    UUID getTransactionId() {
        return transactionId;
    }

    UUID getAccountId() {
        return accountId;
    }

    int getRiskScore() {
        return riskScore;
    }

    RiskLevel getRiskLevel() {
        return riskLevel;
    }

    Status getStatus() {
        return status;
    }

    UUID getReviewedBy() {
        return reviewedBy;
    }

    Instant getReviewedAt() {
        return reviewedAt;
    }

    String getReviewNote() {
        return reviewNote;
    }
}
