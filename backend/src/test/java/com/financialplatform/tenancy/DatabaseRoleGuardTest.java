package com.financialplatform.tenancy;

import com.financialplatform.support.IntegrationTest;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

class DatabaseRoleGuardTest extends IntegrationTest {

    @Test
    void rejectsARoleThatBypassesRowLevelSecurity() {
        assertThatThrownBy(() -> new DatabaseRoleGuard(tenants.admin()).verify())
                .isInstanceOf(IllegalStateException.class);
    }
}
