package com.financialplatform.support;

import java.time.Instant;
import java.util.UUID;

import com.financialplatform.security.Role;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Cada test parte de dos tenants nuevos, así que no hace falta limpiar la base. */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestInfrastructure.class)
public abstract class IntegrationTest {

    @Autowired
    protected MockMvc mvc;

    @Autowired
    protected TestTenants tenants;

    protected UUID tenantA;
    protected UUID tenantB;
    protected String operatorA;
    protected String operatorB;

    @BeforeEach
    void createTenants() {
        tenantA = tenants.createTenant();
        tenantB = tenants.createTenant();
        operatorA = tenants.tokenFor(tenantA, Role.OPERATOR);
        operatorB = tenants.tokenFor(tenantB, Role.OPERATOR);
    }

    protected ResultActions getAs(String token, String path) throws Exception {
        return mvc.perform(get(path).header(HttpHeaders.AUTHORIZATION, "Bearer " + token));
    }

    protected ResultActions postAs(String token, String path, String json) throws Exception {
        return mvc.perform(post(path).header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON).content(json));
    }

    protected ResultActions putAs(String token, String path, String json) throws Exception {
        return mvc.perform(put(path).header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON).content(json));
    }

    /** Registra un movimiento en EUR con país y fecha propios, y devuelve su id. */
    protected String registerTransaction(String token, String accountId, String direction, String amount,
                                         String country, Instant occurredAt) throws Exception {
        return idOf(mvc.perform(post("/api/v1/accounts/" + accountId + "/transactions")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .header("Idempotency-Key", UUID.randomUUID())
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"direction": "%s", "amount": %s, "currency": "EUR", "channel": "ONLINE",
                         "country": "%s", "occurredAt": "%s"}""".formatted(direction, amount, country, occurredAt)))
                .andExpect(status().isCreated()));
    }

    protected ResultActions postTransaction(String token, String accountId, String key, String direction,
                                            String amount) throws Exception {
        return mvc.perform(post("/api/v1/accounts/" + accountId + "/transactions")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .header("Idempotency-Key", key)
                .contentType(MediaType.APPLICATION_JSON)
                .content(transactionJson(direction, amount, "EUR")));
    }

    protected static String transactionJson(String direction, String amount, String currency) {
        return """
                {"direction": "%s", "amount": %s, "currency": "%s", "channel": "ONLINE",
                 "counterparty": "Comercio de prueba", "country": "ES", "occurredAt": "2026-01-15T10:00:00Z"}
                """.formatted(direction, amount, currency);
    }

    protected String createCustomer(String token) throws Exception {
        return createCustomer(token, "ref-" + UUID.randomUUID());
    }

    protected String createCustomer(String token, String externalRef) throws Exception {
        return idOf(postAs(token, "/api/v1/customers", """
                {"externalRef": "%s", "fullName": "Cliente Sintético"}""".formatted(externalRef))
                .andExpect(status().isCreated()));
    }

    protected String openAccount(String token) throws Exception {
        return openAccount(token, createCustomer(token), "acc-" + UUID.randomUUID().toString().substring(0, 20));
    }

    protected String openAccount(String token, String customerId, String number) throws Exception {
        return idOf(postAs(token, "/api/v1/accounts", accountJson(customerId, number))
                .andExpect(status().isCreated()));
    }

    protected static String accountJson(String customerId, String number) {
        return """
                {"customerId": "%s", "number": "%s", "currency": "EUR"}""".formatted(customerId, number);
    }

    protected static String idOf(ResultActions result) throws Exception {
        return JsonPath.read(result.andReturn().getResponse().getContentAsString(), "$.id");
    }
}
