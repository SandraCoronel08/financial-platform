package com.financialplatform.tenancy;

import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.util.UUID;

import jakarta.persistence.EntityManager;
import org.hibernate.Session;
import org.springframework.orm.jpa.vendor.HibernateJpaDialect;
import org.springframework.transaction.TransactionDefinition;

/**
 * Informa el tenant a PostgreSQL al abrir cada transacción, para que RLS lo aplique.
 * El valor es local a la transacción y no sobrevive en la conexión al volver al pool.
 */
class TenantJpaDialect extends HibernateJpaDialect {

    @Override
    public Object beginTransaction(EntityManager entityManager, TransactionDefinition definition) throws SQLException {
        Object transactionData = super.beginTransaction(entityManager, definition);
        TenantContext.current().ifPresent(tenantId -> setTenant(entityManager, tenantId));
        return transactionData;
    }

    private static void setTenant(EntityManager entityManager, UUID tenantId) {
        entityManager.unwrap(Session.class).doWork(connection -> {
            try (PreparedStatement statement =
                    connection.prepareStatement("SELECT set_config('app.tenant_id', ?, true)")) {
                statement.setString(1, tenantId.toString());
                statement.execute();
            }
        });
    }
}
