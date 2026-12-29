package com.financialplatform.support;

import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.NoSuchAlgorithmException;
import java.security.interfaces.RSAPrivateKey;
import java.security.interfaces.RSAPublicKey;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.test.context.DynamicPropertyRegistrar;
import org.testcontainers.postgresql.PostgreSQLContainer;

/** PostgreSQL real con los mismos roles separados que en producción, y una clave JWT generada al vuelo. */
@TestConfiguration(proxyBeanMethods = false)
public class TestInfrastructure {

    @Bean
    PostgreSQLContainer postgres() {
        return new PostgreSQLContainer("postgres:18-alpine").withInitScript("db/roles.sql");
    }

    @Bean
    DynamicPropertyRegistrar databaseProperties(PostgreSQLContainer postgres) {
        return registry -> {
            registry.add("spring.datasource.url", postgres::getJdbcUrl);
            registry.add("spring.datasource.username", () -> "platform_app");
            registry.add("spring.datasource.password", () -> "local-test-app");
            registry.add("spring.flyway.user", () -> "platform_owner");
            registry.add("spring.flyway.password", () -> "local-test-owner");
        };
    }

    @Bean
    KeyPair jwtKeys() throws NoSuchAlgorithmException {
        KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
        generator.initialize(2048);
        return generator.generateKeyPair();
    }

    /** Con el perfil keycloak, Spring crea el decodificador a partir del emisor. */
    @Bean
    @Profile("!keycloak")
    JwtDecoder jwtDecoder(KeyPair jwtKeys) {
        return NimbusJwtDecoder.withPublicKey((RSAPublicKey) jwtKeys.getPublic()).build();
    }

    /** Usa el superusuario del contenedor, que ignora RLS, para preparar datos y verificar resultados. */
    @Bean
    TestTenants testTenants(PostgreSQLContainer postgres, KeyPair jwtKeys) {
        var admin = new JdbcTemplate(new DriverManagerDataSource(
                postgres.getJdbcUrl(), postgres.getUsername(), postgres.getPassword()));
        return new TestTenants(admin, (RSAPublicKey) jwtKeys.getPublic(), (RSAPrivateKey) jwtKeys.getPrivate());
    }
}
