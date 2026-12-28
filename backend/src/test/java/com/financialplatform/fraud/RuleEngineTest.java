package com.financialplatform.fraud;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

import com.financialplatform.transaction.TransactionDetails;
import com.financialplatform.transaction.TransactionDetails.Channel;
import com.financialplatform.transaction.TransactionDetails.Direction;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static com.financialplatform.fraud.FraudRule.ACCOUNT_DRAIN;
import static com.financialplatform.fraud.FraudRule.HIGH_VELOCITY;
import static com.financialplatform.fraud.FraudRule.STRUCTURING;
import static com.financialplatform.fraud.FraudRule.UNUSUAL_AMOUNT;
import static com.financialplatform.fraud.FraudRule.UNUSUAL_COUNTRY;
import static org.assertj.core.api.Assertions.assertThat;

/** Comprueba cada regla justo en su umbral, con los valores por defecto. */
class RuleEngineTest {

    private static final FraudThresholds DEFAULTS = FraudThresholds.defaults("EUR");
    private static final BigDecimal LARGE_BALANCE = new BigDecimal("1000000");

    @ParameterizedTest
    @CsvSource({"249.99, 5, false", "250, 5, true", "250, 4, false"})
    void unusualAmount(String amount, long previousDebits, boolean expected) {
        var activity = new AccountActivity(previousDebits, new BigDecimal("50"), 0, 0, 0, 0);

        assertThat(rules(debit(amount), LARGE_BALANCE, activity).contains(UNUSUAL_AMOUNT)).isEqualTo(expected);
        assertThat(rules(credit(amount), LARGE_BALANCE, activity)).doesNotContain(UNUSUAL_AMOUNT);
    }

    @ParameterizedTest
    @CsvSource({"3, false", "4, true"})
    void highVelocityCountsTheCurrentTransaction(long recent, boolean expected) {
        var activity = new AccountActivity(0, null, recent, 0, 0, 0);

        assertThat(rules(debit("1"), LARGE_BALANCE, activity).contains(HIGH_VELOCITY)).isEqualTo(expected);
    }

    @ParameterizedTest
    @CsvSource({"5, 0, true", "4, 0, false", "5, 1, false"})
    void unusualCountry(long withCountry, long inSameCountry, boolean expected) {
        var activity = new AccountActivity(0, null, 0, withCountry, inSameCountry, 0);

        assertThat(rules(debit("1"), LARGE_BALANCE, activity).contains(UNUSUAL_COUNTRY)).isEqualTo(expected);
    }

    @Test
    void missingCountryIsNotUnusual() {
        var transaction = new TransactionDetails(Direction.DEBIT, BigDecimal.ONE, "EUR", Channel.ONLINE, null, null,
                Instant.EPOCH);

        assertThat(rules(transaction, LARGE_BALANCE, new AccountActivity(0, null, 0, 5, 0, 0))).isEmpty();
    }

    @ParameterizedTest
    @CsvSource({"1800, 2000, true", "1799.99, 2000, false", "1000, 1000, true", "999.99, 1000, false"})
    void accountDrain(String amount, String balance, boolean expected) {
        var none = new AccountActivity(0, null, 0, 0, 0, 0);

        assertThat(rules(debit(amount), new BigDecimal(balance), none).contains(ACCOUNT_DRAIN)).isEqualTo(expected);
    }

    @ParameterizedTest
    @CsvSource({"9000, 2, true", "8999.99, 2, false", "9999.99, 2, true", "10000, 2, false", "9500, 1, false"})
    void structuring(String amount, long nearLimit, boolean expected) {
        var activity = new AccountActivity(0, null, 0, 0, 0, nearLimit);

        assertThat(rules(credit(amount), LARGE_BALANCE, activity).contains(STRUCTURING)).isEqualTo(expected);
    }

    @Test
    void structuringNeedsAConfiguredLimit() {
        var activity = new AccountActivity(0, null, 0, 0, 0, 10);

        assertThat(RuleEngine.evaluate(credit("9500"), LARGE_BALANCE, activity, FraudThresholds.defaults("ARS")))
                .isEmpty();
    }

    @Test
    void evidenceIncludesObservedValuesAndThresholds() {
        var signals = RuleEngine.evaluate(debit("4800.50"), new BigDecimal("5000.0000"),
                new AccountActivity(0, null, 0, 0, 0, 0), DEFAULTS);

        assertThat(signals).singleElement().satisfies(signal -> assertThat(signal.evidence())
                .containsEntry("amount", "4800.5")
                .containsEntry("balanceBefore", "5000")
                .containsEntry("thresholdPercent", "90")
                .containsEntry("thresholdMinAmount", "1000"));
    }

    @ParameterizedTest
    @CsvSource({"30, LOW", "39, LOW", "40, MEDIUM", "69, MEDIUM", "70, HIGH", "100, HIGH"})
    void riskLevels(int score, RiskLevel expected) {
        assertThat(RiskLevel.of(score)).isEqualTo(expected);
    }

    private static List<FraudRule> rules(TransactionDetails transaction, BigDecimal balance, AccountActivity activity) {
        return RuleEngine.evaluate(transaction, balance, activity, DEFAULTS).stream()
                .map(RuleEngine.Signal::rule).toList();
    }

    private static TransactionDetails debit(String amount) {
        return transaction(Direction.DEBIT, amount);
    }

    private static TransactionDetails credit(String amount) {
        return transaction(Direction.CREDIT, amount);
    }

    private static TransactionDetails transaction(Direction direction, String amount) {
        return new TransactionDetails(direction, new BigDecimal(amount), "EUR", Channel.ONLINE, null, "ES",
                Instant.EPOCH);
    }
}
