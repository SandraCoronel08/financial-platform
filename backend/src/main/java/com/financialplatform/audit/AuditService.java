package com.financialplatform.audit;

import java.util.UUID;

import com.financialplatform.security.PlatformUser;
import jakarta.persistence.EntityManager;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/** Registra en la misma transacción que la operación: se confirman o se descartan juntas. */
@Service
public class AuditService {

    private final EntityManager entityManager;

    AuditService(EntityManager entityManager) {
        this.entityManager = entityManager;
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void record(String action, String entityType, UUID entityId) {
        var user = (PlatformUser) SecurityContextHolder.getContext().getAuthentication().getPrincipal();
        entityManager.persist(new AuditLog(user.userId(), action, entityType, entityId, user.client()));
    }
}
