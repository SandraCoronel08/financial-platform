package com.financialplatform.tenancy;

import java.util.UUID;

import org.hibernate.context.spi.CurrentTenantIdentifierResolver;

/** Alimenta los filtros de {@code @TenantId} de Hibernate. */
class TenantIdentifierResolver implements CurrentTenantIdentifierResolver<UUID> {

    /** Hibernate no admite null. Este valor no corresponde a ningún tenant, así que no devuelve filas. */
    private static final UUID NO_TENANT = new UUID(0, 0);

    @Override
    public UUID resolveCurrentTenantIdentifier() {
        return TenantContext.current().orElse(NO_TENANT);
    }

    @Override
    public boolean validateExistingCurrentSessions() {
        return true;
    }
}
