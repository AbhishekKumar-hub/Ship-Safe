package dev.shipsafe.core.sdk;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import dev.shipsafe.core.common.Hashing;
import dev.shipsafe.core.common.TenantFilter;
import dev.shipsafe.core.common.UnauthorizedException;
import dev.shipsafe.core.flag.FlagConfigRepository;
import dev.shipsafe.core.flag.FlagRepository;
import dev.shipsafe.core.flag.FlagService;
import dev.shipsafe.core.project.ApiKey;
import dev.shipsafe.core.project.ApiKeyRepository;
import dev.shipsafe.core.project.Environment;
import dev.shipsafe.core.project.EnvironmentRepository;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

class SdkConfigServiceTest {

    ApiKeyRepository apiKeys = mock(ApiKeyRepository.class);
    EnvironmentRepository environments = mock(EnvironmentRepository.class);
    FlagRepository flags = mock(FlagRepository.class);
    FlagConfigRepository configs = mock(FlagConfigRepository.class);
    SdkConfigCache cache = mock(SdkConfigCache.class);

    ApiKey key = new ApiKey(1L, 5L, "web", "ss_abcdefg", Hashing.sha256("ss_secret"));

    SdkConfigService service(boolean cacheEnabled) {
        return new SdkConfigService(apiKeys, environments, flags, configs, mock(FlagService.class), cache,
                mock(TenantFilter.class), JsonMapper.builder().build(), cacheEnabled);
    }

    void keyIsValid() {
        when(apiKeys.findByKeyHashAndRevokedFalse(Hashing.sha256("ss_secret"))).thenReturn(Optional.of(key));
    }

    void databaseHasVersion(long version) {
        when(environments.currentConfigVersion(5L)).thenReturn(version);
        when(environments.findByIdAndOrgId(5L, 1L)).thenReturn(Optional.of(new Environment(1L, 2L, "production")));
        when(configs.findByEnvironmentIdAndOrgId(5L, 1L)).thenReturn(List.of());
        when(flags.findByProjectIdAndOrgId(2L, 1L)).thenReturn(List.of());
    }

    @Test
    void unknownOrRevokedKeyIsUnauthorized() {
        when(apiKeys.findByKeyHashAndRevokedFalse(any())).thenReturn(Optional.empty());

        assertThrows(UnauthorizedException.class, () -> service(true).get("ss_wrong", null));
    }

    @Test
    void cacheHitAnswersWithoutTouchingTheFlagTables() {
        keyIsValid();
        when(cache.get(5L)).thenReturn(Optional.of(new SdkConfigCache.Cached(4, "{\"cached\":true}")));

        var result = service(true).get("ss_secret", null);

        assertEquals("{\"cached\":true}", result.body());
        assertEquals(4, result.version());
        verifyNoInteractions(flags, configs);
        verify(environments, never()).currentConfigVersion(anyLong());
    }

    @Test
    void cacheHitWithTheSameEtagIsNotModified() {
        keyIsValid();
        when(cache.get(5L)).thenReturn(Optional.of(new SdkConfigCache.Cached(4, "{}")));

        var result = service(true).get("ss_secret", "\"4\"");

        assertTrue(result.notModified());
        assertEquals(null, result.body());
    }

    @Test
    void cacheMissBuildsFromMysqlAndFillsTheCache() {
        keyIsValid();
        databaseHasVersion(7);
        when(cache.get(5L)).thenReturn(Optional.empty());

        var result = service(true).get("ss_secret", null);

        assertFalse(result.notModified());
        assertEquals("{\"version\":7,\"flags\":[]}", result.body());
        verify(cache).put(5L, 7, "{\"version\":7,\"flags\":[]}");
    }

    @Test
    void doesNotCacheWhenTheVersionChangedWhileBuilding() {
        keyIsValid();
        databaseHasVersion(7);
        when(environments.currentConfigVersion(5L)).thenReturn(7L, 8L); // a change landed during the build
        when(cache.get(5L)).thenReturn(Optional.empty());

        service(true).get("ss_secret", null);

        verify(cache, never()).put(anyLong(), anyLong(), any());
    }

    @Test
    void cacheMissWithMatchingEtagSkipsBuildingTheBody() {
        keyIsValid();
        databaseHasVersion(7);
        when(cache.get(5L)).thenReturn(Optional.empty());

        var result = service(true).get("ss_secret", "7");

        assertTrue(result.notModified());
        verifyNoInteractions(flags, configs);
    }

    @Test
    void cacheSwitchedOffNeverTouchesRedis() {
        keyIsValid();
        databaseHasVersion(7);

        var result = service(false).get("ss_secret", null);

        assertEquals(7, result.version());
        verifyNoInteractions(cache);
    }
}
