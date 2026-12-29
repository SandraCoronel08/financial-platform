package com.financialplatform.security;

/**
 * Todos leen. OPERATOR registra clientes, cuentas y movimientos; ANALYST revisa alertas de fraude.
 * Están separados para que nadie revise las alertas de lo que registra. ADMIN hace ambas cosas y ajusta umbrales.
 */
public enum Role {
    ADMIN, OPERATOR, ANALYST
}
