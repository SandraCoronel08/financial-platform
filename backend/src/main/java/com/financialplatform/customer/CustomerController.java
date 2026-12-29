package com.financialplatform.customer;

import java.time.Instant;
import java.util.UUID;

import com.financialplatform.audit.AgentReadable;
import com.financialplatform.shared.PageResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/customers")
class CustomerController {

    record CreateCustomerRequest(@NotBlank @Size(max = 64) String externalRef,
                                 @NotBlank @Size(max = 200) String fullName) {
    }

    record CustomerResponse(UUID id, String externalRef, String fullName, Customer.Status status, Instant createdAt) {
        static CustomerResponse of(Customer c) {
            return new CustomerResponse(c.getId(), c.getExternalRef(), c.getFullName(), c.getStatus(), c.getCreatedAt());
        }
    }

    private final CustomerService customers;

    CustomerController(CustomerService customers) {
        this.customers = customers;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    CustomerResponse create(@Valid @RequestBody CreateCustomerRequest request) {
        return CustomerResponse.of(customers.create(request.externalRef(), request.fullName()));
    }

    @AgentReadable(action = "CUSTOMER_READ", entity = "customer")
    @GetMapping("/{id}")
    CustomerResponse get(@PathVariable UUID id) {
        return CustomerResponse.of(customers.get(id));
    }

    @GetMapping
    PageResponse<CustomerResponse> list(@RequestParam(defaultValue = "0") @Min(0) int page,
                                        @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        return PageResponse.of(customers.list(page, size), CustomerResponse::of);
    }
}
