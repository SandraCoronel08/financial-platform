package com.financialplatform.fraud;

import java.math.BigDecimal;
import java.util.Set;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;

/**
 * Umbrales de las reglas para una moneda.
 *
 * @param historyDays             días de historial que se comparan; nunca menos que las demás ventanas
 * @param minHistory              operaciones previas necesarias para saber qué es habitual
 * @param structuringLimit        límite de control que se intentaría eludir; null desactiva la regla
 * @param structuringMarginPercent cuánto por debajo del límite se considera "justo por debajo"
 */
@Embeddable
record FraudThresholds(
        @Min(30) @Max(365) int historyDays,
        @Min(1) @Max(1000) int minHistory,
        @NotNull @DecimalMin("1") @Digits(integer = 4, fraction = 2)
        @Column(precision = 6, scale = 2) BigDecimal unusualAmountMultiplier,
        @Min(1) @Max(1440) int velocityWindowMinutes,
        @Min(2) @Max(1000) int velocityCount,
        @Min(1) @Max(100) int drainPercent,
        @NotNull @PositiveOrZero @Digits(integer = 15, fraction = 4)
        @Column(precision = 19, scale = 4) BigDecimal drainMinAmount,
        @Positive @Digits(integer = 15, fraction = 4)
        @Column(precision = 19, scale = 4) BigDecimal structuringLimit,
        @Min(1) @Max(50) int structuringMarginPercent,
        @Min(1) @Max(720) int structuringWindowHours,
        @Min(2) @Max(1000) int structuringCount) {

    private static final Set<String> CURRENCIES_WITH_DEFAULT_LIMIT = Set.of("EUR", "USD");

    /** Un límite de 10 000 no tiene sentido en cualquier moneda: en las demás hay que configurarlo. */
    static FraudThresholds defaults(String currency) {
        return new FraudThresholds(90, 5, new BigDecimal("5"), 10, 5, 90, new BigDecimal("1000"),
                CURRENCIES_WITH_DEFAULT_LIMIT.contains(currency) ? new BigDecimal("10000") : null, 10, 72, 3);
    }

    /** Importe mínimo que cuenta como "justo por debajo" del límite. Requiere {@code structuringLimit}. */
    BigDecimal structuringFloor() {
        return structuringLimit.multiply(BigDecimal.valueOf(100 - structuringMarginPercent)).movePointLeft(2);
    }
}
