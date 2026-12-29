package com.financialplatform.transaction;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * Se publica al registrar un movimiento nuevo, dentro de su transacción y con la cuenta bloqueada.
 * Si quien lo escucha falla, el movimiento no se registra.
 */
public record TransactionRegistered(UUID transactionId, UUID accountId, BigDecimal balanceBefore,
                                    TransactionDetails details) {
}
