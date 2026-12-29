package com.financialplatform.fraud;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import com.financialplatform.audit.AgentReadable;
import com.financialplatform.security.PlatformUser;
import com.financialplatform.shared.PageResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/fraud-alerts")
class FraudAlertController {

    record ReviewRequest(@NotNull FraudAlert.Status status, @Size(max = 2000) String note) {
    }

    record AlertSummary(UUID id, UUID transactionId, UUID accountId, int riskScore, RiskLevel riskLevel,
                        FraudAlert.Status status, Instant createdAt) {
        static AlertSummary of(FraudAlert a) {
            return new AlertSummary(a.getId(), a.getTransactionId(), a.getAccountId(), a.getRiskScore(),
                    a.getRiskLevel(), a.getStatus(), a.getCreatedAt());
        }
    }

    record SignalResponse(FraudRule rule, int score, Map<String, String> evidence) {
    }

    record AlertResponse(UUID id, UUID transactionId, UUID accountId, int riskScore, RiskLevel riskLevel,
                         FraudAlert.Status status, UUID reviewedBy, Instant reviewedAt, String reviewNote,
                         Instant createdAt, List<SignalResponse> signals) {
        static AlertResponse of(FraudAlertService.AlertWithSignals found) {
            FraudAlert a = found.alert();
            return new AlertResponse(a.getId(), a.getTransactionId(), a.getAccountId(), a.getRiskScore(),
                    a.getRiskLevel(), a.getStatus(), a.getReviewedBy(), a.getReviewedAt(), a.getReviewNote(),
                    a.getCreatedAt(), found.signals().stream()
                    .map(s -> new SignalResponse(s.getRule(), s.getScore(), s.getEvidence())).toList());
        }
    }

    private final FraudAlertService alerts;

    FraudAlertController(FraudAlertService alerts) {
        this.alerts = alerts;
    }

    @GetMapping
    PageResponse<AlertSummary> list(@RequestParam(required = false) FraudAlert.Status status,
                                    @RequestParam(required = false) RiskLevel riskLevel,
                                    @RequestParam(defaultValue = "0") @Min(0) int page,
                                    @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        return PageResponse.of(alerts.list(status, riskLevel, page, size), AlertSummary::of);
    }

    @AgentReadable(action = "FRAUD_ALERT_READ", entity = "fraud_alert")
    @GetMapping("/{id}")
    AlertResponse get(@PathVariable UUID id) {
        return AlertResponse.of(alerts.get(id));
    }

    @PostMapping("/{id}/review")
    AlertResponse review(@PathVariable UUID id, @Valid @RequestBody ReviewRequest request,
                         @AuthenticationPrincipal PlatformUser reviewer) {
        return AlertResponse.of(alerts.review(id, request.status(), request.note(), reviewer.userId()));
    }
}
