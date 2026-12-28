package com.financialplatform.customer;

import java.util.UUID;

import com.financialplatform.audit.AuditService;
import com.financialplatform.shared.ConflictException;
import com.financialplatform.shared.NotFoundException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class CustomerService {

    private final CustomerRepository customers;
    private final AuditService audit;

    CustomerService(CustomerRepository customers, AuditService audit) {
        this.customers = customers;
        this.audit = audit;
    }

    @Transactional
    public Customer create(String externalRef, String fullName) {
        if (customers.existsByExternalRef(externalRef)) {
            throw new ConflictException("Ya existe un cliente con esa referencia");
        }
        Customer customer = customers.save(new Customer(externalRef, fullName));
        audit.record("CUSTOMER_CREATED", "customer", customer.getId());
        return customer;
    }

    public Customer get(UUID id) {
        return customers.findById(id).orElseThrow(() -> new NotFoundException("Cliente no encontrado"));
    }

    public Page<Customer> list(int page, int size) {
        return customers.findAll(PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt", "id")));
    }
}
