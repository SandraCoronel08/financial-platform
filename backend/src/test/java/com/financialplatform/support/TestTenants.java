package com.financialplatform.support;

import java.security.interfaces.RSAPrivateKey;
import java.security.interfaces.RSAPublicKey;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import com.financialplatform.security.Role;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;

/** Crea tenants y usuarios sintéticos, y firma sus tokens. */
public class TestTenants {

    public static final String BACKEND = "financial-backend";

    private final JdbcTemplate admin;
    private final NimbusJwtEncoder encoder;

    TestTenants(JdbcTemplate admin, RSAPublicKey publicKey, RSAPrivateKey privateKey) {
        this.admin = admin;
        this.encoder = NimbusJwtEncoder.withKeyPair(publicKey, privateKey).build();
    }

    /** Conexión que ignora RLS. */
    public JdbcTemplate admin() {
        return admin;
    }

    public UUID createTenant() {
        return createTenant(UUID.randomUUID());
    }

    public UUID createTenant(UUID id) {
        admin.update("INSERT INTO tenant (id, code, name, status) VALUES (?, ?, 'Entidad de prueba', 'ACTIVE')",
                id, id.toString());
        return id;
    }

    public UUID createUser(UUID tenantId, String subject, Role role) {
        UUID id = UUID.randomUUID();
        admin.update("INSERT INTO app_user (tenant_id, id, subject, role, status) VALUES (?, ?, ?, ?, 'ACTIVE')",
                tenantId, id, subject, role.name());
        return id;
    }

    /** Crea un usuario con ese rol y devuelve su token. */
    public String tokenFor(UUID tenantId, Role role) {
        String subject = "user-" + UUID.randomUUID();
        createUser(tenantId, subject, role);
        return token(tenantId.toString(), subject, Instant.now().plus(Duration.ofHours(8)));
    }

    /** Token de una aplicación para personas, con permiso de lectura y escritura. */
    public String token(String tenantClaim, String subject, Instant expiresAt) {
        return token(tenantClaim, subject, expiresAt, BACKEND, "bank:read bank:write", "web-prueba");
    }

    /** Token como los que obtiene el servidor MCP: mismo usuario, pero de solo lectura. */
    public String agentTokenFor(UUID tenantId, Role role) {
        String subject = "user-" + UUID.randomUUID();
        createUser(tenantId, subject, role);
        return token(tenantId.toString(), subject, Instant.now().plus(Duration.ofHours(8)),
                BACKEND, "bank:read", "mcp-server");
    }

    /** Los valores null se omiten del token. */
    public String token(String tenantClaim, String subject, Instant expiresAt, String audience, String scope,
                        String client) {
        var claims = JwtClaimsSet.builder()
                .subject(subject)
                .issuedAt(expiresAt.minus(Duration.ofHours(8)))
                .expiresAt(expiresAt);
        if (audience != null) {
            claims.audience(List.of(audience));
        }
        addClaim(claims, "tenant_id", tenantClaim);
        addClaim(claims, "scope", scope);
        addClaim(claims, "azp", client);
        return encoder.encode(JwtEncoderParameters.from(claims.build())).getTokenValue();
    }

    private static void addClaim(JwtClaimsSet.Builder claims, String name, String value) {
        if (value != null) {
            claims.claim(name, value);
        }
    }
}
