package dev.shipsafe.core.project;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;

@Entity
@Table(name = "projects")
public class Project {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private Long orgId;

    private String name;

    private String projectKey;

    private Instant createdAt;

    protected Project() {
    }

    public Project(Long orgId, String name, String projectKey) {
        this.orgId = orgId;
        this.name = name;
        this.projectKey = projectKey;
        this.createdAt = Instant.now();
    }

    public Long getId() {
        return id;
    }

    public Long getOrgId() {
        return orgId;
    }

    public String getName() {
        return name;
    }

    public String getProjectKey() {
        return projectKey;
    }
}
