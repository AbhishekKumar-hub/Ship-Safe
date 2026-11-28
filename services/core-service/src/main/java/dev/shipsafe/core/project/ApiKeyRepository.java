package dev.shipsafe.core.project;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ApiKeyRepository extends JpaRepository<ApiKey, Long> {

    List<ApiKey> findByEnvironmentIdAndOrgId(Long environmentId, Long orgId);

    Optional<ApiKey> findByIdAndOrgId(Long id, Long orgId);

    Optional<ApiKey> findByKeyHashAndRevokedFalse(String keyHash);
}
