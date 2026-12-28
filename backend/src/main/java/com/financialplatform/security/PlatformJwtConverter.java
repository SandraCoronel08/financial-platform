package com.financialplatform.security;

import java.util.List;
import java.util.UUID;

import com.financialplatform.tenancy.TenantContext;
import org.springframework.core.convert.converter.Converter;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.InvalidBearerTokenException;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

/** Convierte un JWT ya verificado en un usuario. El rol sale de la base, no del token. */
@Component
class PlatformJwtConverter implements Converter<Jwt, AbstractAuthenticationToken> {

    static final String TENANT_CLAIM = "tenant_id";

    private final AppUserRepository users;
    private final TransactionTemplate transaction;

    PlatformJwtConverter(AppUserRepository users, TransactionTemplate transaction) {
        this.users = users;
        this.transaction = transaction;
    }

    @Override
    public AbstractAuthenticationToken convert(Jwt jwt) {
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
        return UsernamePasswordAuthenticationToken.authenticated(
                new PlatformUser(tenantId, user.getId(), user.getRole()),
                null,
                List.of(new SimpleGrantedAuthority("ROLE_" + user.getRole())));
    }

    private static UUID tenantId(Jwt jwt) {
        try {
            return UUID.fromString(jwt.getClaimAsString(TENANT_CLAIM));
        } catch (IllegalArgumentException | NullPointerException e) {
            throw new InvalidBearerTokenException("Token sin tenant válido");
        }
    }
}
