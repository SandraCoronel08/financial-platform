package com.financialplatform.account;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import com.financialplatform.audit.AgentReadable;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
class AccountController {

    record OpenAccountRequest(@NotNull UUID customerId,
                              @NotBlank @Size(max = 34) String number,
                              @NotNull @Pattern(regexp = "[A-Z]{3}") String currency) {
    }

    record AccountResponse(UUID id, UUID customerId, String number, String currency, BigDecimal balance,
                           Account.Status status, Instant createdAt) {
        static AccountResponse of(Account a) {
            return new AccountResponse(a.getId(), a.getCustomerId(), a.getNumber(), a.getCurrency(), a.getBalance(),
                    a.getStatus(), a.getCreatedAt());
        }
    }

    private final AccountService accounts;

    AccountController(AccountService accounts) {
        this.accounts = accounts;
    }

    @PostMapping("/accounts")
    @ResponseStatus(HttpStatus.CREATED)
    AccountResponse open(@Valid @RequestBody OpenAccountRequest request) {
        return AccountResponse.of(accounts.open(request.customerId(), request.number(), request.currency()));
    }

    @AgentReadable(action = "ACCOUNT_READ", entity = "account")
    @GetMapping("/accounts/{id}")
    AccountResponse get(@PathVariable UUID id) {
        return AccountResponse.of(accounts.get(id));
    }

    @GetMapping("/customers/{customerId}/accounts")
    List<AccountResponse> listByCustomer(@PathVariable UUID customerId) {
        return accounts.listByCustomer(customerId).stream().map(AccountResponse::of).toList();
    }
}
