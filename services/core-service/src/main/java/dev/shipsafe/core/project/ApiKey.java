package dev.shipsafe.core.project;

import dev.shipsafe.core.common.TenantEntity;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;

/** The full key is shown once at creation. We keep only its hash and a short prefix for display. */
@Entity
@Table(name = "api_keys")
public class ApiKey extends TenantEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private Long environmentId;

    private String name;

    private String keyPrefix;

    private String keyHash;

    private boolean revoked;

    private Instant createdAt;

    protected ApiKey() {
    }

    public ApiKey(Long orgId, Long environmentId, String name, String keyPrefix, String keyHash) {
        this.orgId = orgId;
        this.environmentId = environmentId;
        this.name = name;
        this.keyPrefix = keyPrefix;
        this.keyHash = keyHash;
        this.createdAt = Instant.now();
    }

    public Long getId() {
        return id;
    }

    public Long getEnvironmentId() {
        return environmentId;
    }

    public String getName() {
        return name;
    }

    public String getKeyPrefix() {
        return keyPrefix;
    }

    public String getKeyHash() {
        return keyHash;
    }

    public boolean isRevoked() {
        return revoked;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public void revoke() {
        this.revoked = true;
    }
}
