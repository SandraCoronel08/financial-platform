package com.financialplatform.customer;

import com.financialplatform.tenancy.TenantEntity;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;

@Entity
public class Customer extends TenantEntity {

    public enum Status {
        ACTIVE, INACTIVE
    }

    private String externalRef;
    private String fullName;

    @Enumerated(EnumType.STRING)
    private Status status;

    protected Customer() {
    }

    Customer(String externalRef, String fullName) {
        this.externalRef = externalRef;
        this.fullName = fullName;
        this.status = Status.ACTIVE;
    }

    public String getExternalRef() {
        return externalRef;
    }

    public String getFullName() {
        return fullName;
    }

    public Status getStatus() {
        return status;
    }
}
