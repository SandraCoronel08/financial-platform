package com.financialplatform.customer;

import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

interface CustomerRepository extends JpaRepository<Customer, UUID> {

    boolean existsByExternalRef(String externalRef);
}
