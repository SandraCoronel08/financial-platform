package com.financialplatform.api;

import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

import com.financialplatform.security.Role;
import com.financialplatform.support.IntegrationTest;
import com.financialplatform.support.TestTenants;
import org.junit.jupiter.api.Test;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class AuthorizationTest extends IntegrationTest {

    private static final String CUSTOMERS = "/api/v1/customers";
    private static final String NEW_CUSTOMER = """
            {"externalRef": "auth-1", "fullName": "Cliente Sintético"}""";

    private final Instant later = Instant.now().plus(Duration.ofHours(1));

    @Test
    void requiresAToken() throws Exception {
        mvc.perform(get(CUSTOMERS)).andExpect(status().isUnauthorized());
    }

    @Test
    void analystReadsButDoesNotWrite() throws Exception {
        String analyst = tenants.tokenFor(tenantA, Role.ANALYST);

        getAs(analyst, CUSTOMERS).andExpect(status().isOk());
        postAs(analyst, CUSTOMERS, NEW_CUSTOMER).andExpect(status().isForbidden());
    }

    @Test
    void adminWrites() throws Exception {
        postAs(tenants.tokenFor(tenantA, Role.ADMIN), CUSTOMERS, NEW_CUSTOMER).andExpect(status().isCreated());
    }

    @Test
    void aUserIsNotValidInAnotherTenant() throws Exception {
        tenants.createUser(tenantA, "ana", Role.ADMIN);

        getAs(tenants.token(tenantA.toString(), "ana", later), CUSTOMERS).andExpect(status().isOk());
        getAs(tenants.token(tenantB.toString(), "ana", later), CUSTOMERS).andExpect(status().isUnauthorized());
    }

    @Test
    void rejectsInvalidTokens() throws Exception {
        tenants.createUser(tenantA, "ana", Role.ADMIN);
        String tenant = tenantA.toString();

        for (String token : new String[] {
                tenants.token(null, "ana", later),
                tenants.token("no-es-uuid", "ana", later),
                tenants.token(UUID.randomUUID().toString(), "ana", later),
                tenants.token(tenant, "ana", Instant.now().minus(Duration.ofHours(1))),
                tenants.token(tenant, "ana", later) + "x"}) {
            getAs(token, CUSTOMERS).andExpect(status().isUnauthorized());
        }
    }

    @Test
    void rejectsTokensIssuedForAnotherService() throws Exception {
        tenants.createUser(tenantA, "ana", Role.ADMIN);

        for (String audience : new String[] {null, "mcp-server"}) {
            getAs(tenants.token(tenantA.toString(), "ana", later, audience, "bank:read bank:write", "web"), CUSTOMERS)
                    .andExpect(status().isUnauthorized());
        }
    }

    @Test
    void aTokenWithoutScopesCanDoNothing() throws Exception {
        tenants.createUser(tenantA, "ana", Role.ADMIN);
        String token = tenants.token(tenantA.toString(), "ana", later, TestTenants.BACKEND, null, "web");

        getAs(token, CUSTOMERS).andExpect(status().isForbidden());
        postAs(token, CUSTOMERS, NEW_CUSTOMER).andExpect(status().isForbidden());
    }

    @Test
    void disablingAUserOrTenantTakesEffectImmediately() throws Exception {
        tenants.createUser(tenantA, "ana", Role.ADMIN);
        String ana = tenants.token(tenantA.toString(), "ana", later);
        getAs(ana, CUSTOMERS).andExpect(status().isOk());

        tenants.admin().update("UPDATE app_user SET status = 'DISABLED' WHERE tenant_id = ? AND subject = 'ana'", tenantA);
        getAs(ana, CUSTOMERS).andExpect(status().isUnauthorized());

        tenants.admin().update("UPDATE tenant SET status = 'SUSPENDED' WHERE id = ?", tenantB);
        getAs(operatorB, CUSTOMERS).andExpect(status().isUnauthorized());
    }
}
