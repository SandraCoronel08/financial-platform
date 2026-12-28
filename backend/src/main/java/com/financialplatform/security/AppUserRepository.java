package com.financialplatform.security;

import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;

interface AppUserRepository extends Repository<AppUser, UUID> {

    /** Exige que tanto el usuario como su tenant estén activos. */
    @Query(nativeQuery = true, value = """
            SELECT u.* FROM app_user u
            JOIN tenant t ON t.id = u.tenant_id
            WHERE u.subject = :subject AND u.status = 'ACTIVE' AND t.status = 'ACTIVE'
            """)
    Optional<AppUser> findActive(String subject);
}
