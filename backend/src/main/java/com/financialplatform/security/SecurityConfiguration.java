package com.financialplatform.security;

import java.util.Arrays;

import jakarta.servlet.DispatcherType;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.authorization.AuthorityAuthorizationManager;
import org.springframework.security.authorization.AuthorizationManager;
import org.springframework.security.authorization.AuthorizationManagers;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.oauth2.server.resource.web.authentication.BearerTokenAuthenticationFilter;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.intercept.RequestAuthorizationContext;

@Configuration(proxyBeanMethods = false)
class SecurityConfiguration {

    @Bean
    SecurityFilterChain apiSecurity(HttpSecurity http, PlatformJwtConverter jwtConverter) {
        return http
                .csrf(AbstractHttpConfigurer::disable) // API sin cookies ni sesión
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(requests -> requests
                        .dispatcherTypeMatchers(DispatcherType.ERROR).permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/v1/**")
                        .access(allowed(Scopes.READ, Role.ADMIN, Role.OPERATOR, Role.ANALYST))
                        .requestMatchers(HttpMethod.POST, "/api/v1/fraud-alerts/**")
                        .access(allowed(Scopes.WRITE, Role.ADMIN, Role.ANALYST))
                        .requestMatchers(HttpMethod.PUT, "/api/v1/fraud-settings/**")
                        .access(allowed(Scopes.WRITE, Role.ADMIN))
                        .requestMatchers(HttpMethod.POST, "/api/v1/**")
                        .access(allowed(Scopes.WRITE, Role.ADMIN, Role.OPERATOR))
                        .anyRequest().denyAll())
                .oauth2ResourceServer(server -> server.jwt(jwt -> jwt.jwtAuthenticationConverter(jwtConverter)))
                .addFilterAfter(new TenantContextFilter(), BearerTokenAuthenticationFilter.class)
                .build();
    }

    /** Exige a la vez el permiso del token y uno de los roles: un token de solo lectura no escribe con ningún rol. */
    private static AuthorizationManager<RequestAuthorizationContext> allowed(String scope, Role... roles) {
        return AuthorizationManagers.allOf(
                AuthorityAuthorizationManager.hasAuthority("SCOPE_" + scope),
                AuthorityAuthorizationManager.hasAnyRole(Arrays.stream(roles).map(Role::name).toArray(String[]::new)));
    }
}
