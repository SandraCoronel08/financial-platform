package com.financialplatform.security;

import com.financialplatform.tenancy.TenantEntity;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;

@Entity
class AppUser extends TenantEntity {

    enum Status {
        ACTIVE, DISABLED
    }

    private String subject;

    @Enumerated(EnumType.STRING)
    private Role role;

    @Enumerated(EnumType.STRING)
    private Status status;

    protected AppUser() {
    }

    Role getRole() {
        return role;
    }
}
