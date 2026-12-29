package com.financialplatform.security;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import com.financialplatform.tenancy.TenantContext;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.convert.converter.Converter;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.InvalidBearerTokenException;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Convierte un JWT ya verificado en un usuario. El rol sale de la base, no del token.
 * Solo acepta tokens emitidos para este backend: uno destinado a otro servicio no sirve aquí.
 */
@Component
class PlatformJwtConverter implements Converter<Jwt, AbstractAuthenticationToken> {

    static final String TENANT_CLAIM = "tenant_id";

    private final AppUserRepository users;
    private final TransactionTemplate transaction;
    private final String audience;

    PlatformJwtConverter(AppUserRepository users, TransactionTemplate transaction,
                         @Value("${platform.security.audience}") String audience) {
        this.users = users;
        this.transaction = transaction;
        this.audience = audience;
    }

    @Override
    public AbstractAuthenticationToken convert(Jwt jwt) {
        if (jwt.getAudience() == null || !jwt.getAudience().contains(audience)) {
            throw new InvalidBearerTokenException("Token emitido para otro servicio");
        }
        UUID tenantId = tenantId(jwt);
        String subject = jwt.getSubject();
        if (subject == null) {
            throw new InvalidBearerTokenException("Token sin sujeto");
        }
        AppUser user;
        try (var _ = TenantContext.open(tenantId)) {
            user = transaction.execute(_ -> users.findActive(subject).orElse(null));
        }
        if (user == null) {
            throw new InvalidBearerTokenException("Usuario o tenant no habilitado");
        }
        List<String> scopes = scopes(jwt);
        List<GrantedAuthority> authorities = new ArrayList<>();
        authorities.add(new SimpleGrantedAuthority("ROLE_" + user.getRole()));
        scopes.forEach(scope -> authorities.add(new SimpleGrantedAuthority("SCOPE_" + scope)));
        return UsernamePasswordAuthenticationToken.authenticated(
                new PlatformUser(tenantId, user.getId(), user.getRole(), jwt.getClaimAsString("azp"),
                        !scopes.contains(Scopes.WRITE)),
                null, authorities);
    }

    private static List<String> scopes(Jwt jwt) {
        String scope = jwt.getClaimAsString("scope");
        return scope == null || scope.isBlank() ? List.of() : List.of(scope.trim().split("\\s+"));
    }

    private static UUID tenantId(Jwt jwt) {
        try {
            return UUID.fromString(jwt.getClaimAsString(TENANT_CLAIM));
        } catch (IllegalArgumentException | NullPointerException e) {
            throw new InvalidBearerTokenException("Token sin tenant válido");
        }
    }
}
