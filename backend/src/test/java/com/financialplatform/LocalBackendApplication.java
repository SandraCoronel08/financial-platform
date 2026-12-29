package com.financialplatform;

import java.util.UUID;

import com.financialplatform.security.Role;
import com.financialplatform.support.TestInfrastructure;
import com.financialplatform.support.TestTenants;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Profile;

/**
 * Arranque local con PostgreSQL efímero y dos entidades de prueba: {@code ./mvnw spring-boot:test-run}.
 * Con {@code -Dspring-boot.run.profiles=keycloak} usa las entidades y usuarios de {@code keycloak/realm.json}.
 */
public class LocalBackendApplication {

    public static void main(String[] args) {
        SpringApplication.from(BackendApplication::main)
                .with(TestInfrastructure.class, DemoTenants.class, KeycloakTenants.class)
                .run(args);
    }

    @TestConfiguration(proxyBeanMethods = false)
    @Profile("!keycloak")
    static class DemoTenants {

        /** Los tokens solo sirven para esta ejecución: la clave se genera en cada arranque. */
        @Bean
        ApplicationRunner printDemoTokens(TestTenants tenants) {
            return _ -> {
                for (String name : new String[] {"A", "B"}) {
                    UUID tenant = tenants.createTenant();
                    System.out.printf("%nEntidad %s (%s)%n", name, tenant);
                    for (Role role : Role.values()) {
                        System.out.printf("  %s: %s%n", role, tenants.tokenFor(tenant, role));
                    }
                }
            };
        }
    }

    @TestConfiguration(proxyBeanMethods = false)
    @Profile("keycloak")
    static class KeycloakTenants {

        /** Los identificadores son los de {@code keycloak/realm.json}: los usuarios terminan en 101, 102 y 103. */
        @Bean
        ApplicationRunner createRealmUsers(TestTenants tenants) {
            return _ -> {
                for (String entity : new String[] {"a", "b"}) {
                    UUID tenant = tenants.createTenant(UUID.fromString(entity + "0000000-0000-4000-8000-000000000001"));
                    for (Role role : Role.values()) {
                        tenants.createUser(tenant,
                                entity + "0000000-0000-4000-8000-00000000010" + (role.ordinal() + 1), role);
                    }
                }
            };
        }
    }
}
