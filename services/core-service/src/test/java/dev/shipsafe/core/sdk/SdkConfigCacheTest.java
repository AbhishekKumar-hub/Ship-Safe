package dev.shipsafe.core.sdk;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.data.redis.RedisConnectionFailureException;
import org.springframework.data.redis.core.HashOperations;
import org.springframework.data.redis.core.StringRedisTemplate;

class SdkConfigCacheTest {

    StringRedisTemplate redis = mock(StringRedisTemplate.class);
    @SuppressWarnings("unchecked")
    HashOperations<String, Object, Object> hash = mock(HashOperations.class);
    SdkConfigCache cache = new SdkConfigCache(redis);

    @Test
    void readsVersionAndBodyBack() {
        when(redis.opsForHash()).thenReturn((HashOperations) hash);
        when(hash.entries("sdk:config:5")).thenReturn(Map.of("version", "3", "body", "{}"));

        assertEquals(Optional.of(new SdkConfigCache.Cached(3, "{}")), cache.get(5L));
    }

    @Test
    void emptyRedisEntryIsAMiss() {
        when(redis.opsForHash()).thenReturn((HashOperations) hash);
        when(hash.entries("sdk:config:5")).thenReturn(Map.of());

        assertTrue(cache.get(5L).isEmpty());
    }

    @Test
    void redisDownIsAMissNotAnError() {
        when(redis.opsForHash()).thenThrow(new RedisConnectionFailureException("down"));
        when(redis.delete(any(String.class))).thenThrow(new RedisConnectionFailureException("down"));

        assertTrue(cache.get(5L).isEmpty());
        assertDoesNotThrow(() -> cache.put(5L, 1, "{}"));
        assertDoesNotThrow(() -> cache.evict(5L));
    }
}
