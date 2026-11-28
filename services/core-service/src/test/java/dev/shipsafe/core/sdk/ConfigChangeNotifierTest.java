package dev.shipsafe.core.sdk;

import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import dev.shipsafe.core.project.EnvironmentRepository;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

class ConfigChangeNotifierTest {

    EnvironmentRepository environments = mock(EnvironmentRepository.class);
    SdkConfigCache cache = mock(SdkConfigCache.class);
    ConfigChangeNotifier notifier = new ConfigChangeNotifier(environments, cache);

    @AfterEach
    void cleanUp() {
        TransactionSynchronizationManager.clear();
    }

    @Test
    void raisesTheVersionNowButClearsTheCacheOnlyAfterCommit() {
        TransactionSynchronizationManager.initSynchronization();

        notifier.environmentsChanged(List.of(4L, 5L));

        verify(environments).bumpConfigVersion(List.of(4L, 5L));
        verify(cache, never()).evict(4L);

        TransactionSynchronizationManager.getSynchronizations().forEach(TransactionSynchronization::afterCommit);

        var order = inOrder(cache);
        order.verify(cache).evict(4L);
        order.verify(cache).evict(5L);
    }

    @Test
    void doesNothingWhenTheTransactionRollsBack() {
        TransactionSynchronizationManager.initSynchronization();

        notifier.environmentsChanged(List.of(4L));
        TransactionSynchronizationManager.getSynchronizations().forEach(s -> s.afterCompletion(TransactionSynchronization.STATUS_ROLLED_BACK));

        verify(cache, never()).evict(4L);
    }
}
