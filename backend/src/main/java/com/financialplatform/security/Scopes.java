package com.financialplatform.security;

/** Permisos del token. Limitan lo que puede hacer la aplicación que lo usa, además del rol del usuario. */
final class Scopes {

    static final String READ = "bank:read";
    static final String WRITE = "bank:write";

    private Scopes() {
    }
}
