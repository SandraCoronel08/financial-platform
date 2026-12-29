package com.financialplatform.fraud;

import java.time.Instant;

import com.financialplatform.security.Role;
import com.financialplatform.support.IntegrationTest;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class FraudAlertApiTest extends IntegrationTest {

    private static final String ALERTS = "/api/v1/fraud-alerts";
    private static final String SETTINGS = "/api/v1/fraud-settings/";
    private static final String DISMISS = """
            {"status": "DISMISSED", "note": "El cliente confirmó la operación"}""";

    String account;
    String analystA;

    @BeforeEach
    void createAccount() throws Exception {
        account = openAccount(operatorA);
        analystA = tenants.tokenFor(tenantA, Role.ANALYST);
    }

    @Test
    void anAlertDoesNotBlockTheTransaction() throws Exception {
        String transaction = drainAccount();

        getAs(operatorA, "/api/v1/accounts/" + account).andExpect(jsonPath("$.balance").value(0));
        getAs(analystA, ALERTS + "/" + onlyAlert()).andExpect(status().isOk())
                .andExpect(jsonPath("$.transactionId").value(transaction))
                .andExpect(jsonPath("$.status").value("OPEN"))
                .andExpect(jsonPath("$.riskLevel").value("MEDIUM"))
                .andExpect(jsonPath("$.signals", hasSize(1)))
                .andExpect(jsonPath("$.signals[0].rule").value("ACCOUNT_DRAIN"))
                .andExpect(jsonPath("$.signals[0].evidence.balanceBefore").value("2000"));
    }

    @Test
    void ifTheAlertCannotBeSavedNeitherIsTheTransaction() throws Exception {
        registerTransaction(operatorA, account, "CREDIT", "2000", "ES", Instant.parse("2026-01-01T10:00:00Z"));
        tenants.admin().execute("REVOKE INSERT ON fraud_alert FROM platform_app");
        try {
            assertThatThrownBy(() -> postTransaction(operatorA, account, "k", "DEBIT", "2000"))
                    .hasStackTraceContaining("permission denied for table fraud_alert");
        } finally {
            tenants.admin().execute("GRANT INSERT ON fraud_alert TO platform_app");
        }

        getAs(operatorA, "/api/v1/accounts/" + account).andExpect(jsonPath("$.balance").value(2000));
    }

    @Test
    void replayingATransactionDoesNotDuplicateTheAlert() throws Exception {
        postTransaction(operatorA, account, "k1", "CREDIT", "2000").andExpect(status().isCreated());
        postTransaction(operatorA, account, "k2", "DEBIT", "2000").andExpect(status().isCreated());
        postTransaction(operatorA, account, "k2", "DEBIT", "2000").andExpect(status().isOk());

        getAs(analystA, ALERTS).andExpect(jsonPath("$.totalItems").value(1));
    }

    @Test
    void filtersAlerts() throws Exception {
        drainAccount();

        getAs(analystA, ALERTS + "?status=OPEN&riskLevel=MEDIUM").andExpect(jsonPath("$.items", hasSize(1)));
        getAs(analystA, ALERTS + "?status=CONFIRMED").andExpect(jsonPath("$.items", hasSize(0)));
        getAs(analystA, ALERTS + "?riskLevel=HIGH").andExpect(jsonPath("$.items", hasSize(0)));
        getAs(analystA, ALERTS + "?status=OTRO").andExpect(status().isBadRequest());
    }

    @Test
    void analystReviewsAndResolves() throws Exception {
        drainAccount();
        String review = ALERTS + "/" + onlyAlert() + "/review";

        postAs(analystA, review, """
                {"status": "IN_REVIEW"}""").andExpect(status().isOk());
        postAs(analystA, review, """
                {"status": "CONFIRMED", "note": " "}""").andExpect(status().isUnprocessableContent());
        postAs(analystA, review, DISMISS).andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("DISMISSED"))
                .andExpect(jsonPath("$.reviewedBy").isNotEmpty())
                .andExpect(jsonPath("$.reviewNote").value("El cliente confirmó la operación"));
        postAs(analystA, review, """
                {"status": "CONFIRMED", "note": "Cambio de opinión"}""").andExpect(status().isUnprocessableContent());

        assertThat(tenants.admin().queryForList(
                "SELECT action FROM audit_log WHERE tenant_id = ? AND entity_type = 'fraud_alert' ORDER BY created_at",
                String.class, tenantA))
                .containsExactly("FRAUD_ALERT_IN_REVIEW", "FRAUD_ALERT_DISMISSED");
    }

    @Test
    void operatorCannotReview() throws Exception {
        drainAccount();

        postAs(operatorA, ALERTS + "/" + onlyAlert() + "/review", DISMISS).andExpect(status().isForbidden());
    }

    @Test
    void alertsAreInvisibleToOtherTenants() throws Exception {
        drainAccount();
        String alert = ALERTS + "/" + onlyAlert();

        getAs(operatorB, ALERTS).andExpect(jsonPath("$.items", hasSize(0)));
        getAs(operatorB, alert).andExpect(status().isNotFound());
        postAs(tenants.tokenFor(tenantB, Role.ANALYST), alert + "/review", DISMISS).andExpect(status().isNotFound());
    }

    @Test
    void eachTenantAdjustsItsOwnThresholds() throws Exception {
        String admin = tenants.tokenFor(tenantA, Role.ADMIN);
        String relaxed = getAs(admin, SETTINGS + "EUR").andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString()
                .replaceFirst("\"drainMinAmount\":[0-9.]+", "\"drainMinAmount\":5000");

        putAs(admin, SETTINGS + "EUR", relaxed).andExpect(status().isOk());
        putAs(admin, SETTINGS + "EUR", relaxed).andExpect(status().isOk());

        getAs(admin, SETTINGS + "EUR").andExpect(jsonPath("$.drainMinAmount").value(5000));
        getAs(operatorB, SETTINGS + "EUR").andExpect(jsonPath("$.drainMinAmount").value(1000));
        drainAccount();
        getAs(analystA, ALERTS).andExpect(jsonPath("$.items", hasSize(0)));
    }

    @Test
    void onlyAdminChangesThresholdsAndTheyAreValidated() throws Exception {
        String admin = tenants.tokenFor(tenantA, Role.ADMIN);
        String current = getAs(admin, SETTINGS + "ARS").andExpect(jsonPath("$.structuringLimit").value(nullValue()))
                .andReturn().getResponse().getContentAsString();

        putAs(analystA, SETTINGS + "ARS", current).andExpect(status().isForbidden());
        putAs(operatorA, SETTINGS + "ARS", current).andExpect(status().isForbidden());
        putAs(admin, SETTINGS + "ARS", current.replaceFirst("\"drainPercent\":\\d+", "\"drainPercent\":101"))
                .andExpect(status().isBadRequest());
        putAs(admin, SETTINGS + "ARS", "{}").andExpect(status().isBadRequest());
        putAs(admin, SETTINGS + "ars", current).andExpect(status().isBadRequest());
    }

    /** Ingresa 2000 y los retira al día siguiente; devuelve el id del retiro. */
    private String drainAccount() throws Exception {
        registerTransaction(operatorA, account, "CREDIT", "2000", "ES", Instant.parse("2026-01-01T10:00:00Z"));
        return registerTransaction(operatorA, account, "DEBIT", "2000", "ES", Instant.parse("2026-01-02T10:00:00Z"));
    }

    private String onlyAlert() throws Exception {
        String body = getAs(analystA, ALERTS).andExpect(jsonPath("$.items", hasSize(1)))
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(body, "$.items[0].id");
    }
}
