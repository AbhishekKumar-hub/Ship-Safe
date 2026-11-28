package dev.shipsafe.core.project;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import dev.shipsafe.core.common.TenantFilter;
import dev.shipsafe.core.common.ForbiddenException;
import dev.shipsafe.core.common.Hashing;
import dev.shipsafe.core.common.NotFoundException;
import dev.shipsafe.core.org.Membership;
import dev.shipsafe.core.org.MembershipRepository;
import dev.shipsafe.core.org.OrgAccess;
import dev.shipsafe.core.org.Role;
import dev.shipsafe.core.project.dto.ApiKeyCreatedDto;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

class ApiKeyServiceTest {

    MembershipRepository memberships = mock(MembershipRepository.class);
    EnvironmentRepository environments = mock(EnvironmentRepository.class);
    ApiKeyRepository apiKeys = mock(ApiKeyRepository.class);
    ApiKeyService service = new ApiKeyService(new OrgAccess(memberships, mock(TenantFilter.class)), environments, apiKeys);

    void callerHasRole(Role role) {
        when(memberships.findByOrgIdAndUserId(1L, 7L)).thenReturn(Optional.of(new Membership(1L, 7L, role)));
    }

    @Test
    void storesOnlyTheHashOfTheKey() {
        callerHasRole(Role.DEVELOPER);
        when(environments.findByIdAndOrgId(5L, 1L)).thenReturn(Optional.of(new Environment(1L, 2L, "production")));
        when(apiKeys.save(any(ApiKey.class))).thenAnswer(inv -> inv.getArgument(0));

        ApiKeyCreatedDto created = service.create(1L, 7L, 5L, "web");

        ArgumentCaptor<ApiKey> saved = ArgumentCaptor.forClass(ApiKey.class);
        verify(apiKeys).save(saved.capture());
        assertTrue(created.key().startsWith("ss_"));
        assertNotEquals(created.key(), saved.getValue().getKeyHash());
        assertEquals(Hashing.sha256(created.key()), saved.getValue().getKeyHash());
        assertEquals(created.key().substring(0, 10), saved.getValue().getKeyPrefix());
    }

    @Test
    void viewerCannotCreateKey() {
        callerHasRole(Role.VIEWER);

        assertThrows(ForbiddenException.class, () -> service.create(1L, 7L, 5L, "web"));
        verify(apiKeys, never()).save(any());
    }

    @Test
    void cannotCreateKeyForEnvironmentOfAnotherOrg() {
        callerHasRole(Role.OWNER);
        when(environments.findByIdAndOrgId(5L, 1L)).thenReturn(Optional.empty());

        assertThrows(NotFoundException.class, () -> service.create(1L, 7L, 5L, "web"));
    }

    @Test
    void cannotRevokeKeyOfAnotherOrg() {
        callerHasRole(Role.OWNER);
        when(apiKeys.findByIdAndOrgId(9L, 1L)).thenReturn(Optional.empty());

        assertThrows(NotFoundException.class, () -> service.revoke(1L, 7L, 9L));
    }

    @Test
    void revokeMarksKeyRevoked() {
        callerHasRole(Role.ADMIN);
        ApiKey key = new ApiKey(1L, 5L, "web", "ss_abcdefg", "hash");
        when(apiKeys.findByIdAndOrgId(9L, 1L)).thenReturn(Optional.of(key));

        service.revoke(1L, 7L, 9L);

        assertTrue(key.isRevoked());
    }
}
