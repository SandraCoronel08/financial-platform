package com.financialplatform.fraud;

import java.sql.Types;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;

import com.financialplatform.transaction.TransactionDetails;
import com.financialplatform.transaction.TransactionRegistered;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

/**
 * Resume la actividad en una sola consulta. Las ventanas parten de la fecha de la operación y no del reloj,
 * para que la misma secuencia de movimientos produzca siempre las mismas alertas.
 */
@Component
class AccountActivityReader {

    private final JdbcClient jdbc;

    AccountActivityReader(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    /** SQL nativo sin filtro de tenant: lo aplica RLS. */
    AccountActivity before(TransactionRegistered transaction, FraudThresholds thresholds) {
        TransactionDetails details = transaction.details();
        Instant at = details.occurredAt();
        boolean structuring = thresholds.structuringLimit() != null;
        return jdbc.sql("""
                SELECT count(*) FILTER (WHERE direction = 'DEBIT') AS debits,
                       avg(amount) FILTER (WHERE direction = 'DEBIT') AS average_debit,
                       count(*) FILTER (WHERE occurred_at > :velocityFrom) AS recent,
                       count(country) AS with_country,
                       count(*) FILTER (WHERE country = :country) AS in_same_country,
                       count(*) FILTER (WHERE occurred_at > :structuringFrom AND direction = :direction
                                          AND amount >= :floor AND amount < :limit) AS near_limit
                FROM transaction
                WHERE account_id = :account AND id <> :id AND occurred_at > :historyFrom AND occurred_at <= :at
                """)
                .param("velocityFrom", utc(at.minus(Duration.ofMinutes(thresholds.velocityWindowMinutes()))))
                .param("structuringFrom", utc(at.minus(Duration.ofHours(thresholds.structuringWindowHours()))))
                .param("historyFrom", utc(at.minus(Duration.ofDays(thresholds.historyDays()))))
                .param("at", utc(at))
                .param("country", details.country(), Types.VARCHAR)
                .param("direction", details.direction().name())
                .param("floor", structuring ? thresholds.structuringFloor() : null, Types.NUMERIC)
                .param("limit", thresholds.structuringLimit(), Types.NUMERIC)
                .param("account", transaction.accountId())
                .param("id", transaction.transactionId())
                .query((rs, _) -> new AccountActivity(rs.getLong("debits"), rs.getBigDecimal("average_debit"),
                        rs.getLong("recent"), rs.getLong("with_country"), rs.getLong("in_same_country"),
                        rs.getLong("near_limit")))
                .single();
    }

    private static Object utc(Instant instant) {
        return instant.atOffset(ZoneOffset.UTC);
    }
}
