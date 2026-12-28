package com.financialplatform.tenancy;

import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/** Tenant del hilo actual. No se propaga a otros hilos: hay que abrir un contexto en cada uno. */
public final class TenantContext {

    private static final ThreadLocal<UUID> CURRENT = new ThreadLocal<>();

    private TenantContext() {
    }

    public static Optional<UUID> current() {
        return Optional.ofNullable(CURRENT.get());
    }

    /** Debe abrirse antes de iniciar la transacción, y cerrarse con try-with-resources. */
    public static Scope open(UUID tenantId) {
        Objects.requireNonNull(tenantId, "tenantId");
        UUID previous = CURRENT.get();
        CURRENT.set(tenantId);
        return () -> {
            if (previous == null) {
                CURRENT.remove();
            } else {
                CURRENT.set(previous);
            }
        };
    }

    @FunctionalInterface
    public interface Scope extends AutoCloseable {
        @Override
        void close();
    }
}
