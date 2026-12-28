package com.financialplatform.fraud;

import com.financialplatform.tenancy.TenantEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;

@Entity
class FraudSettings extends TenantEntity {

    @Column(updatable = false)
    private String currency;

    @Embedded
    private FraudThresholds thresholds;

    protected FraudSettings() {
    }

    FraudSettings(String currency, FraudThresholds thresholds) {
        this.currency = currency;
        this.thresholds = thresholds;
    }

    FraudThresholds getThresholds() {
        return thresholds;
    }

    void setThresholds(FraudThresholds thresholds) {
        this.thresholds = thresholds;
    }
}
