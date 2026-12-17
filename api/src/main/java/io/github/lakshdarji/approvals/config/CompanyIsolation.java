package io.github.lakshdarji.approvals.config;

import io.github.lakshdarji.approvals.auth.CurrentUser;
import java.util.Map;
import java.util.UUID;
import org.hibernate.cfg.MultiTenancySettings;
import org.hibernate.context.spi.CurrentTenantIdentifierResolver;
import org.springframework.boot.hibernate.autoconfigure.HibernatePropertiesCustomizer;
import org.springframework.stereotype.Component;

/**
 * Tells Hibernate which company the caller belongs to. Hibernate then adds that company to every
 * query on an entity with a @TenantId, so a query that forgets to filter still can't cross companies.
 * Native SQL isn't covered, so don't use it for company data.
 */
@Component
class CompanyIsolation implements CurrentTenantIdentifierResolver<UUID>, HibernatePropertiesCustomizer {
    /** Matches no company, so code running without a signed-in user sees no rows. */
    private static final UUID NO_COMPANY = new UUID(0, 0);

    @Override
    public UUID resolveCurrentTenantIdentifier() {
        return CurrentUser.find().map(CurrentUser::companyId).orElse(NO_COMPANY);
    }

    @Override
    public boolean validateExistingCurrentSessions() { return true; }

    @Override
    public void customize(Map<String, Object> properties) {
        properties.put(MultiTenancySettings.MULTI_TENANT_IDENTIFIER_RESOLVER, this);
    }
}
