package com.financialplatform.fraud;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.financialplatform.support.IntegrationTest;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;

import static org.assertj.core.api.Assertions.assertThat;

/** Pasa el dataset sintético por la API y compara las alertas de cada operación con las esperadas. */
class FraudScenariosTest extends IntegrationTest {

    private static final Instant START = Instant.parse("2026-01-01T09:00:00Z");

    record Step(String scenario, Instant at, String direction, String amount, String country, String expected) {
    }

    /** Resultado sin identificadores ni fechas de registro, para poder comparar dos ejecuciones. */
    record Outcome(Step step, String rules, Object score, Object level, Object signals) {
    }

    @Test
    void alertsMatchTheDatasetAndAreReproducible() throws Exception {
        List<Outcome> first = replay(operatorA);
        List<Outcome> second = replay(operatorB);

        assertThat(first).isNotEmpty().allSatisfy(outcome ->
                assertThat(outcome.rules()).as("%s", outcome.step()).isEqualTo(outcome.step().expected()));
        assertThat(second).as("misma entrada, mismas alertas").isEqualTo(first);
        assertThat(first).filteredOn(o -> o.step().scenario().equals("toma_de_cuenta") && !o.rules().isEmpty())
                .singleElement().satisfies(o -> {
                    assertThat(o.score()).isEqualTo(100);
                    assertThat(o.level()).isEqualTo("HIGH");
                });
    }

    private List<Outcome> replay(String token) throws Exception {
        List<Step> steps = readSteps();
        Map<String, String> accounts = new HashMap<>();
        List<String> transactions = new ArrayList<>();
        for (Step step : steps) {
            String account = accounts.get(step.scenario());
            if (account == null) {
                account = openAccount(token);
                accounts.put(step.scenario(), account);
            }
            transactions.add(registerTransaction(token, account, step.direction(), step.amount(), step.country(), step.at()));
        }

        Map<String, String> alertByTransaction = new HashMap<>();
        List<Map<String, Object>> alerts = JsonPath.read(body(token, "/api/v1/fraud-alerts?size=100"), "$.items");
        alerts.forEach(a -> alertByTransaction.put((String) a.get("transactionId"), (String) a.get("id")));

        List<Outcome> outcomes = new ArrayList<>();
        for (int i = 0; i < steps.size(); i++) {
            String alertId = alertByTransaction.get(transactions.get(i));
            if (alertId == null) {
                outcomes.add(new Outcome(steps.get(i), "", null, null, null));
                continue;
            }
            Map<String, Object> alert = JsonPath.read(body(token, "/api/v1/fraud-alerts/" + alertId), "$");
            List<String> rules = JsonPath.read(alert, "$.signals[*].rule");
            outcomes.add(new Outcome(steps.get(i), String.join("|", rules), alert.get("riskScore"),
                    alert.get("riskLevel"), alert.get("signals")));
        }
        return outcomes;
    }

    private String body(String token, String path) throws Exception {
        return getAs(token, path).andReturn().getResponse().getContentAsString();
    }

    private static List<Step> readSteps() throws Exception {
        return new ClassPathResource("fraud/scenarios.csv").getContentAsString(StandardCharsets.UTF_8).lines()
                .filter(line -> !line.startsWith("#"))
                .skip(1)
                .map(line -> line.split(",", -1))
                .map(c -> new Step(c[0],
                        START.plus(Duration.ofDays(Long.parseLong(c[1]))).plus(Duration.ofMinutes(Long.parseLong(c[2]))),
                        c[3], c[4], c[5], c[6]))
                .toList();
    }
}
