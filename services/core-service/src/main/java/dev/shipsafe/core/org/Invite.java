package dev.shipsafe.core.org;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;

/** An invite is valid until it is accepted or expires. Only the hash of its token is stored. */
@Entity
@Table(name = "invites")
public class Invite {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private Long orgId;

    private String email;

    @Enumerated(EnumType.STRING)
    private Role role;

    private String tokenHash;

    private Long invitedBy;

    private Instant expiresAt;

    private Instant acceptedAt;

    private Instant createdAt;

    protected Invite() {
    }

    public Invite(Long orgId, String email, Role role, String tokenHash, Long invitedBy, Instant expiresAt) {
        this.orgId = orgId;
        this.email = email;
        this.role = role;
        this.tokenHash = tokenHash;
        this.invitedBy = invitedBy;
        this.expiresAt = expiresAt;
        this.createdAt = Instant.now();
    }

    public Long getId() {
        return id;
    }

    public Long getOrgId() {
        return orgId;
    }

    public String getEmail() {
        return email;
    }

    public Role getRole() {
        return role;
    }

    public Instant getExpiresAt() {
        return expiresAt;
    }

    public boolean isPending() {
        return acceptedAt == null && expiresAt.isAfter(Instant.now());
    }

    public void markAccepted() {
        this.acceptedAt = Instant.now();
    }
}
