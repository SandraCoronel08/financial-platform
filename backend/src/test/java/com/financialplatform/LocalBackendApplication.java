package com.financialplatform;

import java.util.UUID;

import com.financialplatform.security.Role;
import com.financialplatform.support.TestInfrastructure;
import com.financialplatform.support.TestTenants;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;

/** Arranque local con PostgreSQL efímero y dos entidades de prueba: {@code ./mvnw spring-boot:test-run}. */
public class LocalBackendApplication {

    public static void main(String[] args) {
        SpringApplication.from(BackendApplication::main)
                .with(TestInfrastructure.class, DemoTenants.class)
                .run(args);
    }

    @TestConfiguration(proxyBeanMethods = false)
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
}
