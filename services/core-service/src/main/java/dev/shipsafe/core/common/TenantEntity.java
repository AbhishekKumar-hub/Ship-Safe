package dev.shipsafe.core.common;

import jakarta.persistence.MappedSuperclass;
import org.hibernate.annotations.Filter;
import org.hibernate.annotations.FilterDef;
import org.hibernate.annotations.ParamDef;

/**
 * Base class for every table that belongs to one organization.
 * When the "tenant" filter is on, Hibernate adds "org_id = ?" to every query on these tables,
 * even if a developer forgets to write it. See TenantFilter for when it is switched on.
 */
@MappedSuperclass
@FilterDef(name = TenantEntity.FILTER, parameters = @ParamDef(name = "orgId", type = Long.class),
        defaultCondition = "org_id = :orgId")
@Filter(name = TenantEntity.FILTER)
public abstract class TenantEntity {

    public static final String FILTER = "tenant";

    protected Long orgId;

    public Long getOrgId() {
        return orgId;
    }
}
