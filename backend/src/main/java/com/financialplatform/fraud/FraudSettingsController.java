package com.financialplatform.fraud;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Pattern;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/fraud-settings/{currency}")
class FraudSettingsController {

    private final FraudSettingsService settings;

    FraudSettingsController(FraudSettingsService settings) {
        this.settings = settings;
    }

    @GetMapping
    FraudThresholds get(@PathVariable @Pattern(regexp = "[A-Z]{3}") String currency) {
        return settings.get(currency);
    }

    @PutMapping
    FraudThresholds update(@PathVariable @Pattern(regexp = "[A-Z]{3}") String currency,
                           @Valid @RequestBody FraudThresholds thresholds) {
        return settings.update(currency, thresholds);
    }
}
