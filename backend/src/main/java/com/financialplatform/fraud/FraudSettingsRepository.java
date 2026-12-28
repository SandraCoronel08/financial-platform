package com.financialplatform.fraud;

import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

interface FraudSettingsRepository extends JpaRepository<FraudSettings, UUID> {

    Optional<FraudSettings> findByCurrency(String currency);
}
