package com.financialplatform.support;

import java.security.interfaces.RSAPrivateKey;
import java.security.interfaces.RSAPublicKey;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

import com.financialplatform.security.Role;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;

/** Crea tenants y usuarios sintéticos, y firma sus tokens. */
public class TestTenants {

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
        UUID id = UUID.randomUUID();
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

    public String token(String tenantClaim, String subject, Instant expiresAt) {
        var claims = JwtClaimsSet.builder()
                .subject(subject)
                .issuedAt(expiresAt.minus(Duration.ofHours(8)))
                .expiresAt(expiresAt);
        if (tenantClaim != null) {
            claims.claim("tenant_id", tenantClaim);
        }
        return encoder.encode(JwtEncoderParameters.from(claims.build())).getTokenValue();
    }
}
