package dev.shipsafe.core.org;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;

/** One row says: this user has this role in this organization. */
@Entity
@Table(name = "memberships")
public class Membership {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private Long orgId;

    private Long userId;

    @Enumerated(EnumType.STRING)
    private Role role;

    private Instant createdAt;

    protected Membership() {
    }

    public Membership(Long orgId, Long userId, Role role) {
        this.orgId = orgId;
        this.userId = userId;
        this.role = role;
        this.createdAt = Instant.now();
    }

    public Long getOrgId() {
        return orgId;
    }

    public Role getRole() {
        return role;
    }
}
