package com.financialplatform.security;

import java.util.UUID;

/** Usuario autenticado, ya validado contra su tenant. */
public record PlatformUser(UUID tenantId, UUID userId, Role role) {
}
