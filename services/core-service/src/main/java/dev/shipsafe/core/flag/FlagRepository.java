package dev.shipsafe.core.flag;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface FlagRepository extends JpaRepository<Flag, Long> {

    boolean existsByProjectIdAndFlagKey(Long projectId, String flagKey);

    List<Flag> findByProjectIdAndOrgId(Long projectId, Long orgId);

    Optional<Flag> findByIdAndOrgId(Long id, Long orgId);
}
