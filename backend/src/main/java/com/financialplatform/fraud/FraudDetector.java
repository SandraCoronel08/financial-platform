package com.financialplatform.fraud;

import java.util.List;

import com.financialplatform.transaction.TransactionDetails;
import com.financialplatform.transaction.TransactionRegistered;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/** Evalúa cada movimiento al registrarlo. Movimiento y alerta se confirman o se descartan juntos. */
@Component
class FraudDetector {

    private final FraudSettingsService settings;
    private final AccountActivityReader activity;
    private final FraudAlertRepository alerts;
    private final FraudAlertSignalRepository signals;

    FraudDetector(FraudSettingsService settings, AccountActivityReader activity, FraudAlertRepository alerts,
                  FraudAlertSignalRepository signals) {
        this.settings = settings;
        this.activity = activity;
        this.alerts = alerts;
        this.signals = signals;
    }

    @EventListener
    @Transactional(propagation = Propagation.MANDATORY)
    public void onRegistered(TransactionRegistered transaction) {
        TransactionDetails details = transaction.details();
        FraudThresholds thresholds = settings.get(details.currency());
        List<RuleEngine.Signal> found = RuleEngine.evaluate(details, transaction.balanceBefore(),
                activity.before(transaction, thresholds), thresholds);
        if (found.isEmpty()) {
            return;
        }
        int score = Math.min(100, found.stream().mapToInt(signal -> signal.rule().score()).sum());
        FraudAlert alert = alerts.save(new FraudAlert(transaction.transactionId(), transaction.accountId(), score));
        found.forEach(signal -> signals.save(new FraudAlertSignal(alert.getId(), signal)));
    }
}
