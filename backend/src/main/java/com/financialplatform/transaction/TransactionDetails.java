package com.financialplatform.transaction;

import java.math.BigDecimal;
import java.time.Instant;

/** Datos de un movimiento tal como los envía el cliente. */
record TransactionDetails(Direction direction, BigDecimal amount, String currency, Channel channel,
                          String counterparty, String country, Instant occurredAt) {

    enum Direction {
        CREDIT, DEBIT
    }

    enum Channel {
        ONLINE, MOBILE, BRANCH, ATM, CARD
    }
}
