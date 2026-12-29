package com.financialplatform.transaction;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

import com.financialplatform.audit.AgentReadable;
import com.financialplatform.shared.PageResponse;
import com.financialplatform.transaction.TransactionDetails.Channel;
import com.financialplatform.transaction.TransactionDetails.Direction;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
class TransactionController {

    record RegisterTransactionRequest(@NotNull Direction direction,
                                      @NotNull @Positive @Digits(integer = 15, fraction = 4) BigDecimal amount,
                                      @NotNull @Pattern(regexp = "[A-Z]{3}") String currency,
                                      @NotNull Channel channel,
                                      @Size(max = 200) String counterparty,
                                      @Pattern(regexp = "[A-Z]{2}") String country,
                                      @NotNull @PastOrPresent Instant occurredAt) {
        TransactionDetails toDetails() {
            return new TransactionDetails(direction, amount, currency, channel, counterparty, country, occurredAt);
        }
    }

    record TransactionResponse(UUID id, UUID accountId, Direction direction, BigDecimal amount, String currency,
                               BigDecimal balanceAfter, Channel channel, String counterparty, String country,
                               Instant occurredAt, Instant createdAt) {
        static TransactionResponse of(AccountTransaction t) {
            return new TransactionResponse(t.getId(), t.getAccountId(), t.getDirection(), t.getAmount(),
                    t.getCurrency(), t.getBalanceAfter(), t.getChannel(), t.getCounterparty(), t.getCountry(),
                    t.getOccurredAt(), t.getCreatedAt());
        }
    }

    private final TransactionService transactions;

    TransactionController(TransactionService transactions) {
        this.transactions = transactions;
    }

    /** 201 si registra el movimiento; 200 si la clave repite uno ya registrado. */
    @PostMapping("/accounts/{accountId}/transactions")
    ResponseEntity<TransactionResponse> register(
            @PathVariable UUID accountId,
            @RequestHeader("Idempotency-Key") @NotBlank @Size(max = 100) String idempotencyKey,
            @Valid @RequestBody RegisterTransactionRequest request) {
        TransactionService.Result result = transactions.register(accountId, idempotencyKey, request.toDetails());
        return ResponseEntity.status(result.replayed() ? HttpStatus.OK : HttpStatus.CREATED)
                .body(TransactionResponse.of(result.transaction()));
    }

    /** {@code until} limita a lo ocurrido hasta esa fecha, incluida: sirve para ver lo previo a una alerta. */
    @AgentReadable(action = "TRANSACTION_HISTORY_READ", entity = "account")
    @GetMapping("/accounts/{accountId}/transactions")
    PageResponse<TransactionResponse> history(@PathVariable UUID accountId,
                                              @RequestParam(required = false) Instant until,
                                              @RequestParam(defaultValue = "0") @Min(0) int page,
                                              @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        return PageResponse.of(transactions.history(accountId, until, page, size), TransactionResponse::of);
    }

    @AgentReadable(action = "TRANSACTION_READ", entity = "transaction")
    @GetMapping("/transactions/{id}")
    TransactionResponse get(@PathVariable UUID id) {
        return TransactionResponse.of(transactions.get(id));
    }
}
