package com.financialplatform.api;

import java.util.UUID;

import com.financialplatform.support.IntegrationTest;
import org.junit.jupiter.api.Test;

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class CustomerAndAccountApiTest extends IntegrationTest {

    @Test
    void createsAndReadsCustomersAndAccounts() throws Exception {
        String customer = createCustomer(operatorA, "c-1");
        String account = openAccount(operatorA, customer, "ES-1");

        getAs(operatorA, "/api/v1/customers/" + customer).andExpect(status().isOk())
                .andExpect(jsonPath("$.externalRef").value("c-1"))
                .andExpect(jsonPath("$.status").value("ACTIVE"));
        getAs(operatorA, "/api/v1/accounts/" + account).andExpect(status().isOk())
                .andExpect(jsonPath("$.balance").value(0))
                .andExpect(jsonPath("$.currency").value("EUR"));
        getAs(operatorA, "/api/v1/customers/" + customer + "/accounts").andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].id").value(account));
    }

    @Test
    void paginatesCustomers() throws Exception {
        for (int i = 0; i < 3; i++) {
            createCustomer(operatorA);
        }
        getAs(operatorA, "/api/v1/customers?page=1&size=2").andExpect(status().isOk())
                .andExpect(jsonPath("$.items", hasSize(1)))
                .andExpect(jsonPath("$.totalItems").value(3));
        getAs(operatorA, "/api/v1/customers?size=101").andExpect(status().isBadRequest());
    }

    @Test
    void rejectsDuplicates() throws Exception {
        String customer = createCustomer(operatorA, "dup");
        openAccount(operatorA, customer, "dup");

        postAs(operatorA, "/api/v1/customers", """
                {"externalRef": "dup", "fullName": "Otro"}""").andExpect(status().isConflict());
        postAs(operatorA, "/api/v1/accounts", accountJson(customer, "dup")).andExpect(status().isConflict());
    }

    @Test
    void validatesInput() throws Exception {
        postAs(operatorA, "/api/v1/customers", """
                {"externalRef": "", "fullName": "X"}""").andExpect(status().isBadRequest());
        postAs(operatorA, "/api/v1/accounts", accountJson(UUID.randomUUID().toString(), "n"))
                .andExpect(status().isNotFound());
        postAs(operatorA, "/api/v1/accounts", accountJson(createCustomer(operatorA), "n").replace("EUR", "QQQ"))
                .andExpect(status().isUnprocessableContent());
    }
}
