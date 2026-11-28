package dev.shipsafe.core.common;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.hibernate.Session;
import org.springframework.stereotype.Component;

/**
 * Switches the tenant filter on for the current transaction.
 * OrgAccess calls it right after it has checked that the caller is a member of the organization,
 * so the filter always uses an organization the caller really belongs to.
 */
@Component
public class TenantFilter {

    @PersistenceContext
    private EntityManager entityManager;

    /** Must run inside a transaction (all our service methods are @Transactional). */
    public void enable(Long orgId) {
        entityManager.unwrap(Session.class).enableFilter(TenantEntity.FILTER).setParameter("orgId", orgId);
    }
}
