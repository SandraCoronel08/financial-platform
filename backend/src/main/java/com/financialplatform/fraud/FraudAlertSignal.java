package com.financialplatform.fraud;

import java.util.Map;
import java.util.UUID;

import com.financialplatform.tenancy.TenantEntity;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import org.hibernate.annotations.Immutable;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Immutable
class FraudAlertSignal extends TenantEntity {

    private UUID alertId;

    @Enumerated(EnumType.STRING)
    private FraudRule rule;

    private int score;

    @JdbcTypeCode(SqlTypes.JSON)
    private Map<String, String> evidence;

    protected FraudAlertSignal() {
    }

    FraudAlertSignal(UUID alertId, RuleEngine.Signal signal) {
        this.alertId = alertId;
        this.rule = signal.rule();
        this.score = signal.rule().score();
        this.evidence = signal.evidence();
    }

    FraudRule getRule() {
        return rule;
    }

    int getScore() {
        return score;
    }

    Map<String, String> getEvidence() {
        return evidence;
    }
}
