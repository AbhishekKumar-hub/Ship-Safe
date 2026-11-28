package dev.shipsafe.core.sdk;

import dev.shipsafe.core.project.EnvironmentRepository;
import java.util.Collection;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/**
 * Call this from the same transaction that changes a flag. It raises the environment's config version
 * (so the change and the new version are saved together) and, only after the transaction has committed,
 * clears the cached copy and tells every core-service instance (Redis pub/sub) to push the new config
 * to its connected SDKs. Doing this before the commit could let a reader see or cache the old data.
 */
@Component
public class ConfigChangeNotifier {

    /** Redis pub/sub channel. The message is the environment id. */
    public static final String CHANNEL = "sdk:config-changed";

    private static final Logger log = LoggerFactory.getLogger(ConfigChangeNotifier.class);

    private final EnvironmentRepository environments;
    private final SdkConfigCache cache;
    private final StringRedisTemplate redis;

    public ConfigChangeNotifier(EnvironmentRepository environments, SdkConfigCache cache, StringRedisTemplate redis) {
        this.environments = environments;
        this.cache = cache;
        this.redis = redis;
    }

    public void environmentsChanged(Collection<Long> environmentIds) {
        List<Long> ids = List.copyOf(environmentIds);
        if (ids.isEmpty()) {
            return;
        }
        environments.bumpConfigVersion(ids);
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                ids.forEach(id -> {
                    cache.evict(id);
                    publish(id);
                });
            }
        });
    }

    /** If Redis is down the change is still saved. SDKs catch up when they reconnect or poll. */
    private void publish(Long environmentId) {
        try {
            redis.convertAndSend(CHANNEL, String.valueOf(environmentId));
        } catch (DataAccessException e) {
            log.warn("Could not publish config change for environment {}: {}", environmentId, e.getMessage());
        }
    }
}
