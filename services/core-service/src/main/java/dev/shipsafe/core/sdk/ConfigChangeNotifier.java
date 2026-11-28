package dev.shipsafe.core.sdk;

import dev.shipsafe.core.project.EnvironmentRepository;
import java.util.Collection;
import java.util.List;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/**
 * Call this from the same transaction that changes a flag. It raises the environment's config version
 * (so the change and the new version are saved together) and, only after the transaction has committed,
 * clears the cached copy. Clearing before the commit could let a reader cache the old data again.
 */
@Component
public class ConfigChangeNotifier {

    private final EnvironmentRepository environments;
    private final SdkConfigCache cache;

    public ConfigChangeNotifier(EnvironmentRepository environments, SdkConfigCache cache) {
        this.environments = environments;
        this.cache = cache;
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
                ids.forEach(cache::evict);
            }
        });
    }
}
