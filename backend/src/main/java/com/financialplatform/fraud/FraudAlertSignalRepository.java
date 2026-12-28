package com.financialplatform.fraud;

import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

interface FraudAlertSignalRepository extends JpaRepository<FraudAlertSignal, UUID> {

    List<FraudAlertSignal> findByAlertIdOrderByScoreDescRuleAsc(UUID alertId);
}
