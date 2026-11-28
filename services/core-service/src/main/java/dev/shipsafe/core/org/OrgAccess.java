package dev.shipsafe.core.org;

import dev.shipsafe.core.common.ForbiddenException;
import java.util.Arrays;
import org.springframework.stereotype.Component;

/** The one place that answers: may this user do this in this organization? */
@Component
public class OrgAccess {

    private final MembershipRepository memberships;

    public OrgAccess(MembershipRepository memberships) {
        this.memberships = memberships;
    }

    /** Any member may pass when no roles are given. Not a member, or wrong role: 403. */
    public Role requireRole(Long orgId, Long userId, Role... allowed) {
        Role role = memberships.findByOrgIdAndUserId(orgId, userId)
                .map(Membership::getRole)
                .orElseThrow(() -> new ForbiddenException("You are not a member of this organization"));
        if (allowed.length > 0 && !Arrays.asList(allowed).contains(role)) {
            throw new ForbiddenException("Your role (" + role + ") cannot do this");
        }
        return role;
    }
}
