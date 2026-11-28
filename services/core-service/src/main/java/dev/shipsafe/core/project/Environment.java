package dev.shipsafe.core.project;

import dev.shipsafe.core.common.TenantEntity;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;

@Entity
@Table(name = "environments")
public class Environment extends TenantEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private Long projectId;

    private String name;

    private long configVersion;

    private Instant createdAt;

    protected Environment() {
    }

    public Environment(Long orgId, Long projectId, String name) {
        this.orgId = orgId;
        this.projectId = projectId;
        this.name = name;
        this.createdAt = Instant.now();
    }

    public Long getId() {
        return id;
    }

    public Long getProjectId() {
        return projectId;
    }

    public String getName() {
        return name;
    }
}
