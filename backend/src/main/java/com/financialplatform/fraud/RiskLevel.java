package com.financialplatform.fraud;

enum RiskLevel {
    LOW, MEDIUM, HIGH;

    static RiskLevel of(int score) {
        if (score >= 70) {
            return HIGH;
        }
        return score >= 40 ? MEDIUM : LOW;
    }
}
