package com.financialplatform.tenancy;

import jakarta.annotation.PostConstruct;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/** Impide arrancar con un rol de base de datos que ignore RLS. */
@Component
class DatabaseRoleGuard {

    private final JdbcTemplate jdbc;

    DatabaseRoleGuard(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @PostConstruct
    void verify() {
        Boolean bypassesRls = jdbc.queryForObject(
                "SELECT rolsuper OR rolbypassrls FROM pg_roles WHERE rolname = current_user", Boolean.class);
        if (!Boolean.FALSE.equals(bypassesRls)) {
            throw new IllegalStateException(
                    "El rol de base de datos de la aplicación ignora RLS: no puede ser superusuario ni tener BYPASSRLS");
        }
    }
}
