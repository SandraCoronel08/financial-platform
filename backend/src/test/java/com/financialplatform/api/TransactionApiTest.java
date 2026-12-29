package com.financialplatform.api;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.function.IntFunction;

import com.financialplatform.support.IntegrationTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class TransactionApiTest extends IntegrationTest {

    String account;

    @BeforeEach
    void openAccount() throws Exception {
        account = openAccount(operatorA);
    }

    @Test
    void updatesBalanceAndHistory() throws Exception {
        postTransaction(operatorA, account, "k1", "CREDIT", "100.50").andExpect(status().isCreated())
                .andExpect(jsonPath("$.balanceAfter").value(100.5));
        String debit = idOf(postTransaction(operatorA, account, "k2", "DEBIT", "30.2525")
                .andExpect(status().isCreated()));

        assertBalance(70.2475);
        getAs(operatorA, "/api/v1/accounts/" + account + "/transactions").andExpect(status().isOk())
                .andExpect(jsonPath("$.items", hasSize(2)))
                .andExpect(jsonPath("$.items[0].id").value(debit))
                .andExpect(jsonPath("$.items[0].balanceAfter").value(70.2475));
        getAs(operatorA, "/api/v1/transactions/" + debit).andExpect(status().isOk())
                .andExpect(jsonPath("$.direction").value("DEBIT"));
    }

    @Test
    void historyCanStopAtADate() throws Exception {
        Instant alert = Instant.parse("2026-01-10T10:00:00Z");
        String same = registerTransaction(operatorA, account, "CREDIT", "2", "ES", alert);
        registerTransaction(operatorA, account, "CREDIT", "3", "ES", alert.plusSeconds(1));
        String before = registerTransaction(operatorA, account, "CREDIT", "1", "ES", alert.minusSeconds(1));

        getAs(operatorA, "/api/v1/accounts/" + account + "/transactions?until=" + alert).andExpect(status().isOk())
                .andExpect(jsonPath("$.items", hasSize(2)))
                .andExpect(jsonPath("$.items[0].id").value(same))
                .andExpect(jsonPath("$.items[1].id").value(before));
        getAs(operatorA, "/api/v1/accounts/" + account + "/transactions?until=ayer")
                .andExpect(status().isBadRequest());
    }

    @Test
    void rejectedDebitLeavesNoTrace() throws Exception {
        postTransaction(operatorA, account, "k1", "DEBIT", "1").andExpect(status().isUnprocessableContent());

        assertBalance(0);
        getAs(operatorA, "/api/v1/accounts/" + account + "/transactions")
                .andExpect(jsonPath("$.items", hasSize(0)));
    }

    @Test
    void replayingAKeyDoesNotRegisterTwice() throws Exception {
        String first = idOf(postTransaction(operatorA, account, "k1", "CREDIT", "10").andExpect(status().isCreated()));

        postTransaction(operatorA, account, "k1", "CREDIT", "10.00").andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(first));
        postTransaction(operatorA, account, "k1", "CREDIT", "11").andExpect(status().isConflict());
        postTransaction(operatorA, openAccount(operatorA), "k1", "CREDIT", "10").andExpect(status().isConflict());

        assertBalance(10);
    }

    @Test
    void validatesInput() throws Exception {
        for (String amount : List.of("0", "-5", "1.00001")) {
            postTransaction(operatorA, account, "k", "CREDIT", amount).andExpect(status().isBadRequest());
        }
        postAs(operatorA, "/api/v1/accounts/" + account + "/transactions", transactionJson("CREDIT", "1", "EUR"))
                .andExpect(status().isBadRequest()); // sin Idempotency-Key
        mvc.perform(post("/api/v1/accounts/" + account + "/transactions")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + operatorA)
                        .header("Idempotency-Key", "usd")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(transactionJson("CREDIT", "1", "USD")))
                .andExpect(status().isUnprocessableContent());
    }

    @Test
    void blockedAccountRejectsTransactions() throws Exception {
        tenants.admin().update("UPDATE account SET status = 'BLOCKED' WHERE id = ?::uuid", account);

        postTransaction(operatorA, account, "k1", "CREDIT", "10").andExpect(status().isUnprocessableContent());
    }

    @Test
    void concurrentDebitsNeverOverdraw() throws Exception {
        postTransaction(operatorA, account, "inicial", "CREDIT", "50").andExpect(status().isCreated());

        List<Integer> statuses = inParallel(20, i -> "debito-" + i, "DEBIT", "10");

        assertThat(statuses).filteredOn(s -> s == 201).hasSize(5);
        assertThat(statuses).filteredOn(s -> s == 422).hasSize(15);
        assertBalance(0);
    }

    @Test
    void concurrentRetriesRegisterOnce() throws Exception {
        List<Integer> statuses = inParallel(10, _ -> "misma", "CREDIT", "10");

        assertThat(statuses).filteredOn(s -> s == 201).hasSize(1);
        assertThat(statuses).filteredOn(s -> s == 200).hasSize(9);
        assertBalance(10);
    }

    private List<Integer> inParallel(int count, IntFunction<String> key, String direction,
                                     String amount) throws Exception {
        List<Callable<Integer>> calls = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            String idempotencyKey = key.apply(i);
            calls.add(() -> postTransaction(operatorA, account, idempotencyKey, direction, amount)
                    .andReturn().getResponse().getStatus());
        }
        List<Integer> statuses = new ArrayList<>();
        try (var executor = Executors.newFixedThreadPool(count)) {
            for (Future<Integer> future : executor.invokeAll(calls)) {
                statuses.add(future.get());
            }
        }
        return statuses;
    }

    private void assertBalance(double expected) throws Exception {
        getAs(operatorA, "/api/v1/accounts/" + account).andExpect(jsonPath("$.balance").value(expected));
    }
}
