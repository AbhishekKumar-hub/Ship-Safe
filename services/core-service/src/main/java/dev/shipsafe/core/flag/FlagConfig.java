package dev.shipsafe.core.flag;

import dev.shipsafe.core.common.TenantEntity;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Lob;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Instant;

/**
 * The settings of one flag in one environment. Rules and allow list are stored as JSON text.
 * @Version makes two admins saving at once safe: the second save fails instead of overwriting the first.
 */
@Entity
@Table(name = "flag_configs")
public class FlagConfig extends TenantEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private Long flagId;

    private Long environmentId;

    private boolean enabled;

    private String defaultVariant;

    private String offVariant;

    /** Fixed for the life of the flag. Changing it would move every user to a new bucket. */
    private String salt;

    @Lob
    private String allowListJson;

    @Lob
    private String rulesJson;

    @Version
    private long version;

    private Instant updatedAt;

    protected FlagConfig() {
    }

    public FlagConfig(Long orgId, Long flagId, Long environmentId, String defaultVariant, String offVariant, String salt) {
        this.orgId = orgId;
        this.flagId = flagId;
        this.environmentId = environmentId;
        this.enabled = false;
        this.defaultVariant = defaultVariant;
        this.offVariant = offVariant;
        this.salt = salt;
        this.allowListJson = "{}";
        this.rulesJson = "[]";
        this.updatedAt = Instant.now();
    }

    public void update(boolean enabled, String defaultVariant, String offVariant, String allowListJson, String rulesJson) {
        this.enabled = enabled;
        this.defaultVariant = defaultVariant;
        this.offVariant = offVariant;
        this.allowListJson = allowListJson;
        this.rulesJson = rulesJson;
        this.updatedAt = Instant.now();
    }

    public Long getId() {
        return id;
    }

    public Long getFlagId() {
        return flagId;
    }

    public Long getEnvironmentId() {
        return environmentId;
    }

    public boolean isEnabled() {
        return enabled;
    }

    public String getDefaultVariant() {
        return defaultVariant;
    }

    public String getOffVariant() {
        return offVariant;
    }

    public String getSalt() {
        return salt;
    }

    public String getAllowListJson() {
        return allowListJson;
    }

    public String getRulesJson() {
        return rulesJson;
    }

    public long getVersion() {
        return version;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
