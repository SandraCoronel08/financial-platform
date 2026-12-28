package com.financialplatform.fraud;

/** Reglas de riesgo y los puntos que aporta cada una a la alerta. */
enum FraudRule {
    /** Débito muy superior al promedio reciente de la cuenta. */
    UNUSUAL_AMOUNT(40),
    /** Muchos movimientos en poco tiempo. */
    HIGH_VELOCITY(30),
    /** País sin operaciones recientes en la cuenta. */
    UNUSUAL_COUNTRY(30),
    /** Débito que se lleva casi todo el saldo. */
    ACCOUNT_DRAIN(40),
    /** Varios importes justo por debajo de un límite de control. */
    STRUCTURING(50);

    private final int score;

    FraudRule(int score) {
        this.score = score;
    }

    int score() {
        return score;
    }
}
