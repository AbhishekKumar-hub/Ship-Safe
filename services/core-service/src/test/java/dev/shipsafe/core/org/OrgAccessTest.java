package dev.shipsafe.core.org;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.shipsafe.core.common.TenantFilter;
import dev.shipsafe.core.common.ForbiddenException;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class OrgAccessTest {

    MembershipRepository memberships = mock(MembershipRepository.class);
    OrgAccess access = new OrgAccess(memberships, mock(TenantFilter.class));

    @Test
    void nonMemberIsForbidden() {
        when(memberships.findByOrgIdAndUserId(1L, 7L)).thenReturn(Optional.empty());

        assertThrows(ForbiddenException.class, () -> access.requireRole(1L, 7L));
    }

    @Test
    void memberWithAllowedRolePasses() {
        when(memberships.findByOrgIdAndUserId(1L, 7L)).thenReturn(Optional.of(new Membership(1L, 7L, Role.ADMIN)));

        assertEquals(Role.ADMIN, access.requireRole(1L, 7L, Role.OWNER, Role.ADMIN));
    }

    @Test
    void memberWithOtherRoleIsForbidden() {
        when(memberships.findByOrgIdAndUserId(1L, 7L)).thenReturn(Optional.of(new Membership(1L, 7L, Role.VIEWER)));

        assertThrows(ForbiddenException.class, () -> access.requireRole(1L, 7L, Role.OWNER, Role.ADMIN));
    }

    @Test
    void anyMemberPassesWhenNoRoleIsRequired() {
        when(memberships.findByOrgIdAndUserId(1L, 7L)).thenReturn(Optional.of(new Membership(1L, 7L, Role.VIEWER)));

        assertEquals(Role.VIEWER, access.requireRole(1L, 7L));
    }
}
