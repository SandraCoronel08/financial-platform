package com.financialplatform.api;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import com.financialplatform.security.Role;
import com.financialplatform.support.IntegrationTest;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Los agentes usan la identidad del analista con un token de solo lectura. */
class AgentAccessTest extends IntegrationTest {

    private String agent;
    private String customer;
    private String account;
    private String transaction;
    private String alert;

    @BeforeEach
    void createAlert() throws Exception {
        agent = tenants.agentTokenFor(tenantA, Role.ADMIN);
        customer = createCustomer(operatorA);
        account = openAccount(operatorA, customer, "acc-" + UUID.randomUUID().toString().substring(0, 20));
        Instant at = Instant.parse("2026-01-15T10:00:00Z");
        registerTransaction(operatorA, account, "CREDIT", "5000", "ES", at);
        transaction = registerTransaction(operatorA, account, "DEBIT", "4900", "ES", at.plusSeconds(3600));
        String alerts = getAs(operatorA, "/api/v1/fraud-alerts").andReturn().getResponse().getContentAsString();
        alert = JsonPath.read(alerts, "$.items[0].id");
    }

    @Test
    void readsOneResourceAtATimeAndLeavesATrace() throws Exception {
        getAs(agent, "/api/v1/fraud-alerts/" + alert).andExpect(status().isOk());
        getAs(agent, "/api/v1/transactions/" + transaction).andExpect(status().isOk());
        getAs(agent, "/api/v1/accounts/" + account + "/transactions").andExpect(status().isOk());
        getAs(agent, "/api/v1/accounts/" + account).andExpect(status().isOk());
        getAs(agent, "/api/v1/customers/" + customer).andExpect(status().isOk());

        assertThat(agentAudit(tenantA)).containsExactlyInAnyOrder(
                trace("FRAUD_ALERT_READ", alert), trace("TRANSACTION_READ", transaction),
                trace("TRANSACTION_HISTORY_READ", account), trace("ACCOUNT_READ", account),
                trace("CUSTOMER_READ", customer));
    }

    @Test
    void neverWritesEvenWithAnAdminRole() throws Exception {
        postAs(agent, "/api/v1/fraud-alerts/" + alert + "/review", """
                {"status": "DISMISSED", "note": "x"}""").andExpect(status().isForbidden());
        postAs(agent, "/api/v1/customers", """
                {"externalRef": "x", "fullName": "x"}""").andExpect(status().isForbidden());
        postTransaction(agent, account, "k", "CREDIT", "1").andExpect(status().isForbidden());
        putAs(agent, "/api/v1/fraud-settings/EUR", "{}").andExpect(status().isForbidden());
    }

    @Test
    void cannotEnumerateData() throws Exception {
        for (String path : List.of("customers", "fraud-alerts", "fraud-settings/EUR",
                "customers/" + customer + "/accounts")) {
            getAs(agent, "/api/v1/" + path).andExpect(status().isForbidden());
        }
    }

    @Test
    void attemptsOnAnotherTenantAreHiddenButAudited() throws Exception {
        String foreignAgent = tenants.agentTokenFor(tenantB, Role.ANALYST);

        getAs(foreignAgent, "/api/v1/fraud-alerts/" + alert).andExpect(status().isNotFound());

        assertThat(agentAudit(tenantB)).containsExactly(trace("FRAUD_ALERT_READ", alert));
        assertThat(agentAudit(tenantA)).isEmpty();
    }

    @Test
    void rejectsMalformedIds() throws Exception {
        getAs(agent, "/api/v1/accounts/no-es-uuid").andExpect(status().isBadRequest());
    }

    @Test
    void peoplesReadsAreNotAudited() throws Exception {
        getAs(operatorA, "/api/v1/accounts/" + account).andExpect(status().isOk());

        assertThat(tenants.admin().queryForObject(
                "SELECT count(*) FROM audit_log WHERE tenant_id = ? AND action LIKE '%\\_READ'", Long.class, tenantA))
                .isZero();
    }

    private List<Map<String, Object>> agentAudit(UUID tenant) {
        return tenants.admin().queryForList(
                "SELECT action, entity_id::text AS id FROM audit_log WHERE tenant_id = ? AND client = 'mcp-server'",
                tenant);
    }

    private static Map<String, Object> trace(String action, String id) {
        return Map.of("action", action, "id", id);
    }
}
