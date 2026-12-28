package com.financialplatform.tenancy;

import java.util.List;
import java.util.UUID;
import java.util.function.Supplier;

import com.financialplatform.support.IntegrationTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.TestPropertySource;
import org.springframework.transaction.support.TransactionTemplate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Ataca la base con SQL nativo, sin los filtros de Hibernate, para probar que RLS basta por sí solo.
 * El pool tiene una única conexión, así que todos los tenants la reutilizan.
 */
@TestPropertySource(properties = "spring.datasource.hikari.maximum-pool-size=1")
class RowLevelSecurityTest extends IntegrationTest {

    @Autowired
    JdbcTemplate jdbc;

    @Autowired
    TransactionTemplate transaction;

    UUID customerA;
    UUID accountA;

    @BeforeEach
    void createData() throws Exception {
        customerA = UUID.fromString(createCustomer(operatorA));
        accountA = UUID.fromString(openAccount(operatorA, customerA.toString(), "rls-1"));
        postTransaction(operatorA, accountA.toString(), "rls-key", "CREDIT", "10");
    }

    @Test
    void everyTenantTableForcesRowLevelSecurity() {
        List<String> unprotected = tenants.admin().queryForList("""
                SELECT c.relname FROM pg_class c
                JOIN pg_namespace n ON n.oid = c.relnamespace
                WHERE n.nspname = 'public' AND c.relkind IN ('r', 'p')
                  AND c.relname <> 'flyway_schema_history'
                  AND NOT (c.relrowsecurity AND c.relforcerowsecurity
                           AND EXISTS (SELECT 1 FROM pg_policy p WHERE p.polrelid = c.oid))
                """, String.class);

        assertThat(unprotected).isEmpty();
    }

    @Test
    void nativeQueriesOnlySeeTheCurrentTenant() {
        for (String table : List.of("tenant", "app_user", "customer", "account", "transaction", "audit_log")) {
            String count = "SELECT count(*) FROM " + table;
            String countOfA = count + " WHERE " + (table.equals("tenant") ? "id" : "tenant_id") + " = '" + tenantA + "'";

            assertThat(as(tenantA, () -> jdbc.queryForObject(count, Long.class))).as(table).isPositive();
            assertThat(as(tenantB, () -> jdbc.queryForObject(countOfA, Long.class))).as(table).isZero();
        }
    }

    @Test
    void withoutTenantNothingIsVisible() {
        assertThat(transaction.<Long>execute(_ -> jdbc.queryForObject("SELECT count(*) FROM customer", Long.class)))
                .isZero();
        assertThat(jdbc.queryForObject("SELECT count(*) FROM customer", Long.class)).isZero();
    }

    @Test
    void tenantDoesNotSurviveInThePooledConnection() {
        String pid = "SELECT pg_backend_pid()";
        Integer pidOfA = as(tenantA, () -> jdbc.queryForObject(pid, Integer.class));
        Integer pidOfB = as(tenantB, () -> {
            assertThat(jdbc.queryForObject("SELECT current_tenant_id()", UUID.class)).isEqualTo(tenantB);
            return jdbc.queryForObject(pid, Integer.class);
        });

        assertThat(pidOfB).as("misma conexión física").isEqualTo(pidOfA);
        assertThat(jdbc.queryForObject("SELECT current_tenant_id()", UUID.class)).isNull();
    }

    @Test
    void cannotWriteIntoAnotherTenant() {
        assertThatThrownBy(() -> as(tenantB, () -> insertCustomer(tenantA)))
                .isInstanceOf(DataAccessException.class)
                .hasMessageContaining("row-level security");
        assertThatThrownBy(() -> transaction.execute(_ -> insertCustomer(tenantA)))
                .isInstanceOf(DataAccessException.class)
                .hasMessageContaining("row-level security");

        int updated = as(tenantB, () -> jdbc.update("UPDATE account SET balance = 999 WHERE id = ?", accountA));
        assertThat(updated).isZero();
    }

    @Test
    void foreignKeysCannotPointToAnotherTenant() {
        assertThatThrownBy(() -> as(tenantB, () -> jdbc.update("""
                INSERT INTO account (tenant_id, id, customer_id, number, currency, balance, status, created_at)
                VALUES (?, ?, ?, 'x', 'EUR', 0, 'ACTIVE', now())""", tenantB, UUID.randomUUID(), customerA)))
                .isInstanceOf(DataAccessException.class)
                .hasMessageContaining("foreign key");
    }

    @Test
    void ledgerAndAuditAreAppendOnly() {
        for (String sql : List.of(
                "UPDATE transaction SET amount = 1", "DELETE FROM transaction",
                "UPDATE audit_log SET action = 'X'", "DELETE FROM audit_log",
                "UPDATE account SET customer_id = gen_random_uuid()",
                "UPDATE fraud_alert SET risk_score = 1", "DELETE FROM fraud_alert",
                "UPDATE fraud_alert_signal SET score = 1", "DELETE FROM fraud_alert_signal")) {
            assertThatThrownBy(() -> as(tenantA, () -> jdbc.update(sql)))
                    .as(sql)
                    .isInstanceOf(DataAccessException.class)
                    .hasMessageContaining("permission denied");
        }
    }

    private int insertCustomer(UUID tenantId) {
        return jdbc.update("""
                INSERT INTO customer (tenant_id, id, external_ref, full_name, status, created_at)
                VALUES (?, ?, 'intruso', 'Intruso', 'ACTIVE', now())""", tenantId, UUID.randomUUID());
    }

    private <T> T as(UUID tenantId, Supplier<T> action) {
        try (var _ = TenantContext.open(tenantId)) {
            return transaction.execute(_ -> action.get());
        }
    }
}
