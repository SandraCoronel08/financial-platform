package com.financialplatform.fraud;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import com.financialplatform.audit.AuditService;
import com.financialplatform.shared.NotFoundException;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
class FraudAlertService {

    record AlertWithSignals(FraudAlert alert, List<FraudAlertSignal> signals) {
    }

    private final FraudAlertRepository alerts;
    private final FraudAlertSignalRepository signals;
    private final AuditService audit;

    FraudAlertService(FraudAlertRepository alerts, FraudAlertSignalRepository signals, AuditService audit) {
        this.alerts = alerts;
        this.signals = signals;
        this.audit = audit;
    }

    /** Los filtros null no se aplican. */
    public Page<FraudAlert> list(FraudAlert.Status status, RiskLevel riskLevel, int page, int size) {
        Specification<FraudAlert> filter = (alert, _, criteria) -> {
            List<Predicate> conditions = new ArrayList<>();
            if (status != null) {
                conditions.add(criteria.equal(alert.get("status"), status));
            }
            if (riskLevel != null) {
                conditions.add(criteria.equal(alert.get("riskLevel"), riskLevel));
            }
            return criteria.and(conditions.toArray(Predicate[]::new));
        };
        return alerts.findAll(filter, PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt", "id")));
    }

    public AlertWithSignals get(UUID id) {
        return withSignals(alerts.findById(id).orElseThrow(FraudAlertService::notFound));
    }

    @Transactional
    public AlertWithSignals review(UUID id, FraudAlert.Status status, String note, UUID reviewer) {
        FraudAlert alert = alerts.findForUpdate(id).orElseThrow(FraudAlertService::notFound);
        alert.review(status, note, reviewer);
        audit.record("FRAUD_ALERT_" + status, "fraud_alert", id);
        return withSignals(alert);
    }

    private AlertWithSignals withSignals(FraudAlert alert) {
        return new AlertWithSignals(alert, signals.findByAlertIdOrderByScoreDescRuleAsc(alert.getId()));
    }

    private static NotFoundException notFound() {
        return new NotFoundException("Alerta no encontrada");
    }
}
