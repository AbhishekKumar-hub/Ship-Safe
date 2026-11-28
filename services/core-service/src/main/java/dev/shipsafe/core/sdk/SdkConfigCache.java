package dev.shipsafe.core.sdk;

import java.time.Duration;
import java.util.Map;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

/**
 * Keeps the ready-made JSON of one environment in Redis. The cache is only a speed-up:
 * if Redis is down we log a warning and the caller reads MySQL instead.
 * A short life (60 s) limits how long a stale copy could live if an eviction is ever missed.
 */
@Component
public class SdkConfigCache {

    private static final Logger log = LoggerFactory.getLogger(SdkConfigCache.class);
    private static final Duration TTL = Duration.ofSeconds(60);

    public record Cached(long version, String body) {
    }

    private final StringRedisTemplate redis;

    public SdkConfigCache(StringRedisTemplate redis) {
        this.redis = redis;
    }

    public Optional<Cached> get(Long environmentId) {
        try {
            Map<Object, Object> entries = redis.opsForHash().entries(key(environmentId));
            if (entries.isEmpty()) {
                return Optional.empty();
            }
            return Optional.of(new Cached(Long.parseLong((String) entries.get("version")), (String) entries.get("body")));
        } catch (DataAccessException e) {
            log.warn("Config cache read failed for environment {}: {}", environmentId, e.getMessage());
            return Optional.empty();
        }
    }

    public void put(Long environmentId, long version, String body) {
        try {
            redis.opsForHash().putAll(key(environmentId), Map.of("version", String.valueOf(version), "body", body));
            redis.expire(key(environmentId), TTL);
        } catch (DataAccessException e) {
            log.warn("Config cache write failed for environment {}: {}", environmentId, e.getMessage());
        }
    }

    public void evict(Long environmentId) {
        try {
            redis.delete(key(environmentId));
        } catch (DataAccessException e) {
            log.warn("Config cache evict failed for environment {} (it will expire in 60 s): {}", environmentId, e.getMessage());
        }
    }

    private static String key(Long environmentId) {
        return "sdk:config:" + environmentId;
    }
}
