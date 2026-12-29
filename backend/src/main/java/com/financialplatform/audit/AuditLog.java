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
    private String client;

    protected AuditLog() {
    }

    AuditLog(UUID actor, String action, String entityType, UUID entityId, String client) {
        this.actor = actor;
        this.action = action;
        this.entityType = entityType;
        this.entityId = entityId;
        this.client = client;
    }
}
