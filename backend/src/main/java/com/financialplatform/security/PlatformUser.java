package com.financialplatform.security;

import java.util.UUID;

/**
 * Usuario autenticado, ya validado contra su tenant.
 *
 * @param client   aplicación que obtuvo el token, o null si el token no la informa
 * @param readOnly el token no permite escribir, sea cual sea el rol. Así actúan los agentes de IA
 */
public record PlatformUser(UUID tenantId, UUID userId, Role role, String client, boolean readOnly) {
}
