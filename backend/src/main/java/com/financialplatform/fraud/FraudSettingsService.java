package com.financialplatform.fraud;

import com.financialplatform.audit.AuditService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
class FraudSettingsService {

    private final FraudSettingsRepository settings;
    private final AuditService audit;

    FraudSettingsService(FraudSettingsRepository settings, AuditService audit) {
        this.settings = settings;
        this.audit = audit;
    }

    public FraudThresholds get(String currency) {
        return settings.findByCurrency(currency)
                .map(FraudSettings::getThresholds)
                .orElseGet(() -> FraudThresholds.defaults(currency));
    }

    /** Solo afecta a los movimientos siguientes: las alertas guardan los umbrales con que se generaron. */
    @Transactional
    public FraudThresholds update(String currency, FraudThresholds thresholds) {
        FraudSettings current = settings.findByCurrency(currency)
                .orElseGet(() -> settings.save(new FraudSettings(currency, thresholds)));
        current.setThresholds(thresholds);
        audit.record("FRAUD_SETTINGS_UPDATED", "fraud_settings", current.getId());
        return thresholds;
    }
}
