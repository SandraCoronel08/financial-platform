package com.financialplatform.audit;

import java.util.UUID;

import com.financialplatform.tenancy.TenantEntity;
import jakarta.persistence.Entity;

@Entity
class AuditLog extends TenantEntity {

    private UUID actor;
    private String action;
    private String entityType;
    private UUID entityId;

    protected AuditLog() {
    }

    AuditLog(UUID actor, String action, String entityType, UUID entityId) {
        this.actor = actor;
        this.action = action;
        this.entityType = entityType;
        this.entityId = entityId;
    }
}
