package com.financialplatform.transaction;

import java.math.BigDecimal;
import java.time.Instant;

/** Datos de un movimiento tal como los envía el cliente. */
public record TransactionDetails(Direction direction, BigDecimal amount, String currency, Channel channel,
                          String counterparty, String country, Instant occurredAt) {

    public enum Direction {
        CREDIT, DEBIT
    }

    public enum Channel {
        ONLINE, MOBILE, BRANCH, ATM, CARD
    }
}
