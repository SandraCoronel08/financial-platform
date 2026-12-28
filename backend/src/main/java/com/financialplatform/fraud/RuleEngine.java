package com.financialplatform.fraud;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.financialplatform.transaction.TransactionDetails;
import com.financialplatform.transaction.TransactionDetails.Direction;

/** Reglas deterministas y sin estado: el resultado depende solo de los argumentos. */
final class RuleEngine {

    /** Regla activada, con lo observado y el umbral que superó. Los importes van como texto para no perder precisión. */
    record Signal(FraudRule rule, Map<String, String> evidence) {
    }

    private RuleEngine() {
    }

    static List<Signal> evaluate(TransactionDetails transaction, BigDecimal balanceBefore, AccountActivity activity,
                                 FraudThresholds thresholds) {
        List<Signal> signals = new ArrayList<>();
        BigDecimal amount = transaction.amount();
        boolean debit = transaction.direction() == Direction.DEBIT;

        if (debit && activity.debits() >= thresholds.minHistory()
                && amount.compareTo(activity.averageDebit().multiply(thresholds.unusualAmountMultiplier())) >= 0) {
            signals.add(signal(FraudRule.UNUSUAL_AMOUNT,
                    "amount", amount,
                    "averageDebit", activity.averageDebit().setScale(4, RoundingMode.HALF_EVEN),
                    "previousDebits", activity.debits(),
                    "historyDays", thresholds.historyDays(),
                    "thresholdMultiplier", thresholds.unusualAmountMultiplier()));
        }

        long inWindow = activity.recent() + 1;
        if (inWindow >= thresholds.velocityCount()) {
            signals.add(signal(FraudRule.HIGH_VELOCITY,
                    "transactionsInWindow", inWindow,
                    "windowMinutes", thresholds.velocityWindowMinutes(),
                    "thresholdCount", thresholds.velocityCount()));
        }

        if (transaction.country() != null && activity.withCountry() >= thresholds.minHistory()
                && activity.inSameCountry() == 0) {
            signals.add(signal(FraudRule.UNUSUAL_COUNTRY,
                    "country", transaction.country(),
                    "previousTransactionsWithCountry", activity.withCountry(),
                    "historyDays", thresholds.historyDays()));
        }

        if (debit && amount.compareTo(thresholds.drainMinAmount()) >= 0
                && amount.movePointRight(2).compareTo(
                        balanceBefore.multiply(BigDecimal.valueOf(thresholds.drainPercent()))) >= 0) {
            signals.add(signal(FraudRule.ACCOUNT_DRAIN,
                    "amount", amount,
                    "balanceBefore", balanceBefore,
                    "thresholdPercent", thresholds.drainPercent(),
                    "thresholdMinAmount", thresholds.drainMinAmount()));
        }

        if (thresholds.structuringLimit() != null
                && amount.compareTo(thresholds.structuringFloor()) >= 0
                && amount.compareTo(thresholds.structuringLimit()) < 0
                && activity.nearLimit() + 1 >= thresholds.structuringCount()) {
            signals.add(signal(FraudRule.STRUCTURING,
                    "amount", amount,
                    "transactionsNearLimit", activity.nearLimit() + 1,
                    "limit", thresholds.structuringLimit(),
                    "marginPercent", thresholds.structuringMarginPercent(),
                    "windowHours", thresholds.structuringWindowHours(),
                    "thresholdCount", thresholds.structuringCount()));
        }
        return signals;
    }

    private static Signal signal(FraudRule rule, Object... evidence) {
        Map<String, String> values = new LinkedHashMap<>();
        for (int i = 0; i < evidence.length; i += 2) {
            Object value = evidence[i + 1];
            values.put((String) evidence[i], value instanceof BigDecimal d
                    ? d.stripTrailingZeros().toPlainString() : value.toString());
        }
        return new Signal(rule, values);
    }
}
