package dev.shipsafe.core.flag;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import dev.shipsafe.core.common.TenantEntity;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OrderColumn;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.List;

/** A flag lives in a project. Its variants are shared by all 3 environments; each environment has its own config. */
@Entity
@Table(name = "flags")
public class Flag extends TenantEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private Long projectId;

    private String flagKey;

    private String name;

    private String description;

    private Instant createdAt;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "flag_variants", joinColumns = @JoinColumn(name = "flag_id"))
    @OrderColumn(name = "sort_order")
    @Column(name = "variant_key")
    private List<String> variants;

    protected Flag() {
    }

    public Flag(Long orgId, Long projectId, String flagKey, String name, String description, List<String> variants) {
        this.orgId = orgId;
        this.projectId = projectId;
        this.flagKey = flagKey;
        this.name = name;
        this.description = description;
        this.variants = variants;
        this.createdAt = Instant.now();
    }

    public Long getId() {
        return id;
    }

    public Long getProjectId() {
        return projectId;
    }

    public String getFlagKey() {
        return flagKey;
    }

    public String getName() {
        return name;
    }

    public String getDescription() {
        return description;
    }

    public List<String> getVariants() {
        return variants;
    }
}
