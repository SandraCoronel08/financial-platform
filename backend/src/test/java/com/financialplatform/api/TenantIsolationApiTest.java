package com.financialplatform.api;

import java.util.UUID;

import com.financialplatform.support.IntegrationTest;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class TenantIsolationApiTest extends IntegrationTest {

    @Test
    void resourcesOfAnotherTenantLookNonexistent() throws Exception {
        String customer = createCustomer(operatorA);
        String account = openAccount(operatorA, customer, "iso-1");
        String transaction = idOf(postTransaction(operatorA, account, "k1", "CREDIT", "50"));

        for (String path : new String[] {
                "/api/v1/customers/" + customer,
                "/api/v1/customers/" + customer + "/accounts",
                "/api/v1/accounts/" + account,
                "/api/v1/accounts/" + account + "/transactions",
                "/api/v1/transactions/" + transaction}) {
            getAs(operatorA, path).andExpect(status().isOk());
            getAs(operatorB, path).andExpect(status().isNotFound());
        }
        getAs(operatorB, "/api/v1/customers").andExpect(jsonPath("$.items", hasSize(0)));
    }

    @Test
    void cannotOperateOnAnotherTenant() throws Exception {
        String customer = createCustomer(operatorA);
        String account = openAccount(operatorA, customer, "iso-2");

        postAs(operatorB, "/api/v1/accounts", accountJson(customer, "iso-3")).andExpect(status().isNotFound());
        postTransaction(operatorB, account, "k1", "CREDIT", "50").andExpect(status().isNotFound());

        getAs(operatorA, "/api/v1/accounts/" + account).andExpect(jsonPath("$.balance").value(0));
    }

    @Test
    void identifiersAreUniquePerTenant() throws Exception {
        String accountA = openAccount(operatorA, createCustomer(operatorA, "misma-ref"), "mismo-numero");
        String accountB = openAccount(operatorB, createCustomer(operatorB, "misma-ref"), "mismo-numero");

        postTransaction(operatorA, accountA, "misma-clave", "CREDIT", "10").andExpect(status().isCreated());
        postTransaction(operatorB, accountB, "misma-clave", "CREDIT", "20").andExpect(status().isCreated());
    }

    @Test
    void auditBelongsToTheTenantAndUserThatActed() throws Exception {
        UUID customer = UUID.fromString(createCustomer(operatorA));

        var entries = tenants.admin().queryForList("""
                SELECT l.tenant_id, l.action FROM audit_log l
                JOIN app_user u ON u.tenant_id = l.tenant_id AND u.id = l.actor
                WHERE l.entity_id = ?""", customer);

        assertThat(entries).singleElement().satisfies(entry -> {
            assertThat(entry).containsEntry("tenant_id", tenantA);
            assertThat(entry).containsEntry("action", "CUSTOMER_CREATED");
        });
    }
}
